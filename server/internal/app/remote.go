package app

import (
	"context"
	"encoding/json"
	"sort"
	"strings"
	"time"
)

const (
	remotePairTTL    = 5 * time.Minute
	remoteSessionTTL = 12 * time.Hour
	remoteCommandTTL = 5 * time.Minute
)

var remotePermissions = map[string]bool{
	"view":     true,
	"interact": true,
	"system":   true,
}

var remoteCommandTypes = map[string]string{
	"remote.ping":         "view",
	"device.getScreen":    "view",
	"device.tap":          "interact",
	"device.inputText":    "interact",
	"device.swipe":        "interact",
	"device.globalAction": "interact",
	"app.open":            "interact",
}

func normalizeRemotePermissions(values []string) []string {
	seen := map[string]bool{}
	out := []string{}
	for _, value := range values {
		value = strings.TrimSpace(value)
		if !remotePermissions[value] || seen[value] {
			continue
		}
		seen[value] = true
		out = append(out, value)
	}
	if len(out) == 0 {
		return []string{"view", "interact"}
	}
	sort.Strings(out)
	return out
}

func hasRemotePermission(permissions []string, required string) bool {
	if required == "" {
		return true
	}
	for _, item := range permissions {
		if item == required || item == "system" {
			return true
		}
	}
	return false
}

func remotePermissionJSON(permissions []string) []byte {
	raw, _ := json.Marshal(normalizeRemotePermissions(permissions))
	return raw
}

func scanRemotePermissions(raw []byte) []string {
	var out []string
	if err := json.Unmarshal(raw, &out); err != nil {
		return []string{"view", "interact"}
	}
	return normalizeRemotePermissions(out)
}

func (c *requestContext) actRemoteDeviceRegister() (map[string]any, error) {
	if c.User == nil {
		return nil, badRequest("NOT_LOGGED_IN", "请先登录")
	}
	id := strings.TrimSpace(stringArg(c.Body, "deviceId"))
	name := strings.TrimSpace(stringArg(c.Body, "name"))
	platform := strings.TrimSpace(stringArg(c.Body, "platform"))
	version := strings.TrimSpace(stringArg(c.Body, "clientVersion"))
	if id == "" || len(id) > 128 {
		return nil, badRequest("BAD_ARG", "设备 ID 不合法")
	}
	if name == "" {
		name = "未命名设备"
	}
	if len(name) > 64 {
		name = name[:64]
	}
	if platform == "" {
		platform = "unknown"
	}
	if len(platform) > 32 {
		platform = platform[:32]
	}
	if len(version) > 64 {
		version = version[:64]
	}
	now := nowMillis()
	_, err := c.App.db.Exec(c.Ctx, `
		INSERT INTO remote_devices (id, user_id, name, platform, client_version, last_seen_at, created_at, updated_at)
		VALUES ($1,$2,$3,$4,$5,$6,$6,$6)
		ON CONFLICT (id) DO UPDATE SET
			user_id = EXCLUDED.user_id,
			name = EXCLUDED.name,
			platform = EXCLUDED.platform,
			client_version = EXCLUDED.client_version,
			last_seen_at = EXCLUDED.last_seen_at,
			updated_at = EXCLUDED.updated_at
	`, id, c.User.ID, name, platform, version, now)
	if err != nil {
		return nil, err
	}
	return map[string]any{"deviceId": id, "lastSeenAt": now}, nil
}

func (c *requestContext) actRemoteDeviceHeartbeat() (map[string]any, error) {
	if c.User == nil {
		return nil, badRequest("NOT_LOGGED_IN", "请先登录")
	}
	id := strings.TrimSpace(stringArg(c.Body, "deviceId"))
	if id == "" {
		return nil, badRequest("BAD_ARG", "缺少 deviceId")
	}
	now := nowMillis()
	tag, err := c.App.db.Exec(c.Ctx, `
		UPDATE remote_devices SET last_seen_at = $1, updated_at = $1
		WHERE id = $2 AND user_id = $3
	`, now, id, c.User.ID)
	if err != nil {
		return nil, err
	}
	if tag.RowsAffected() == 0 {
		return nil, badRequest("DEVICE_NOT_FOUND", "设备未注册，请重新连接")
	}
	return map[string]any{"lastSeenAt": now}, nil
}

func (c *requestContext) actRemoteDeviceList() (map[string]any, error) {
	if c.User == nil {
		return nil, badRequest("NOT_LOGGED_IN", "请先登录")
	}
	now := nowMillis()
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT id, name, platform, COALESCE(client_version,''), last_seen_at,
		       CASE WHEN last_seen_at >= $2 THEN true ELSE false END
		FROM remote_devices WHERE user_id = $1
		ORDER BY last_seen_at DESC, id ASC LIMIT 100
	`, c.User.ID, now-int64(90*time.Second/time.Millisecond))
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	devices := []map[string]any{}
	for rows.Next() {
		var id, name, platform, version string
		var lastSeen int64
		var online bool
		if err := rows.Scan(&id, &name, &platform, &version, &lastSeen, &online); err != nil {
			return nil, err
		}
		devices = append(devices, map[string]any{
			"deviceId": id, "name": name, "platform": platform,
			"clientVersion": version, "lastSeenAt": lastSeen, "online": online,
		})
	}
	return map[string]any{"devices": devices, "serverTime": now}, nil
}

func (c *requestContext) actRemoteDeviceUnregister() (map[string]any, error) {
	if c.User == nil {
		return nil, badRequest("NOT_LOGGED_IN", "请先登录")
	}
	id := strings.TrimSpace(stringArg(c.Body, "deviceId"))
	if id == "" {
		return nil, badRequest("BAD_ARG", "缺少 deviceId")
	}
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()
	if _, err := tx.Exec(c.Ctx, `UPDATE remote_sessions SET status='revoked', revoked_at=$1
		WHERE user_id=$2 AND (controller_device_id=$3 OR target_device_id=$3) AND status='active'`,
		nowMillis(), c.User.ID, id); err != nil {
		return nil, err
	}
	_, _ = tx.Exec(c.Ctx, `
		DELETE FROM remote_commands
		WHERE target_device_id=$1
		  AND session_id IN (SELECT id FROM remote_sessions WHERE user_id=$2)
	`, id, c.User.ID)
	if _, err := tx.Exec(c.Ctx, `DELETE FROM remote_devices WHERE id=$1 AND user_id=$2`, id, c.User.ID); err != nil {
		return nil, err
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return nil, err
	}
	return map[string]any{}, nil
}

func (c *requestContext) actRemotePairCreate() (map[string]any, error) {
	if c.User == nil {
		return nil, badRequest("NOT_LOGGED_IN", "请先登录")
	}
	deviceID := strings.TrimSpace(stringArg(c.Body, "deviceId"))
	if deviceID == "" {
		return nil, badRequest("BAD_ARG", "缺少 deviceId")
	}
	var owner string
	err := c.App.db.QueryRow(c.Ctx, `SELECT user_id FROM remote_devices WHERE id=$1`, deviceID).Scan(&owner)
	if err != nil || owner != c.User.ID {
		return nil, badRequest("DEVICE_NOT_FOUND", "设备不存在或不属于当前账号")
	}
	permissions := normalizeRemotePermissions(stringListArg(c.Body, "permissions"))
	now := nowMillis()
	expires := now + int64(remotePairTTL/time.Millisecond)
	for attempt := 0; attempt < 5; attempt++ {
		code := remoteCode()
		tag, insertErr := c.App.db.Exec(c.Ctx, `
			INSERT INTO remote_pair_codes (code, user_id, device_id, permissions, expires_at, created_at)
			VALUES ($1,$2,$3,$4,$5,$6)
			ON CONFLICT (code) DO NOTHING
		`, code, c.User.ID, deviceID, remotePermissionJSON(permissions), expires, now)
		if insertErr == nil && tag.RowsAffected() == 1 {
			return map[string]any{
				"code": code, "deviceId": deviceID, "permissions": permissions,
				"expiresAt": expires,
			}, nil
		}
		if insertErr != nil {
			err = insertErr
		}
	}
	return nil, badRequest("CODE_BUSY", "配对码生成失败，请重试")
}

func (c *requestContext) actRemotePairConfirm() (map[string]any, error) {
	if c.User == nil {
		return nil, badRequest("NOT_LOGGED_IN", "请先登录")
	}
	code := strings.ToUpper(strings.TrimSpace(stringArg(c.Body, "code")))
	controllerID := strings.TrimSpace(stringArg(c.Body, "controllerDeviceId"))
	if code == "" || controllerID == "" {
		return nil, badRequest("BAD_ARG", "缺少配对码或控制端设备 ID")
	}
	if len(code) != 6 {
		return nil, badRequest("CODE_INVALID", "配对码必须是 6 位")
	}
	var controllerOwner string
	if err := c.App.db.QueryRow(c.Ctx, `SELECT user_id FROM remote_devices WHERE id=$1`, controllerID).Scan(&controllerOwner); err != nil || controllerOwner != c.User.ID {
		return nil, badRequest("DEVICE_NOT_FOUND", "控制端设备未注册")
	}
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()
	var userID, targetID string
	var rawPerms []byte
	var expires int64
	var usedAt *int64
	err = tx.QueryRow(c.Ctx, `
		SELECT user_id, device_id, permissions, expires_at, used_at
		FROM remote_pair_codes WHERE code=$1 FOR UPDATE
	`, code).Scan(&userID, &targetID, &rawPerms, &expires, &usedAt)
	if err != nil {
		return nil, badRequest("CODE_INVALID", "配对码无效")
	}
	now := nowMillis()
	if userID != c.User.ID || usedAt != nil || expires < now {
		return nil, badRequest("CODE_INVALID", "配对码已过期或已被使用")
	}
	if targetID == controllerID {
		return nil, badRequest("SAME_DEVICE", "不能连接自己")
	}
	var targetOwner string
	if err := tx.QueryRow(c.Ctx, `SELECT user_id FROM remote_devices WHERE id=$1`, targetID).Scan(&targetOwner); err != nil || targetOwner != c.User.ID {
		return nil, badRequest("DEVICE_NOT_FOUND", "目标设备不存在")
	}
	if _, err := tx.Exec(c.Ctx, `UPDATE remote_pair_codes SET used_at=$1 WHERE code=$2`, now, code); err != nil {
		return nil, err
	}
	sessionID := newID("rs")
	sessionExpiry := now + int64(remoteSessionTTL/time.Millisecond)
	perms := scanRemotePermissions(rawPerms)
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO remote_sessions (id,user_id,controller_device_id,target_device_id,permissions,status,expires_at,created_at)
		VALUES ($1,$2,$3,$4,$5,'active',$6,$7)
	`, sessionID, c.User.ID, controllerID, targetID, remotePermissionJSON(perms), sessionExpiry, now); err != nil {
		return nil, err
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return nil, err
	}
	return map[string]any{
		"sessionId": sessionID, "targetDeviceId": targetID,
		"permissions": perms, "expiresAt": sessionExpiry,
	}, nil
}

func (c *requestContext) actRemoteSessionList() (map[string]any, error) {
	if c.User == nil {
		return nil, badRequest("NOT_LOGGED_IN", "请先登录")
	}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT s.id, s.controller_device_id, s.target_device_id, s.permissions, s.status,
		       s.expires_at, s.created_at, COALESCE(d1.name,''), COALESCE(d2.name,'')
		FROM remote_sessions s
		LEFT JOIN remote_devices d1 ON d1.id=s.controller_device_id
		LEFT JOIN remote_devices d2 ON d2.id=s.target_device_id
		WHERE s.user_id=$1 AND s.expires_at >= $2 AND s.status='active'
		ORDER BY s.created_at DESC LIMIT 100
	`, c.User.ID, nowMillis())
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	sessions := []map[string]any{}
	for rows.Next() {
		var id, controller, target, status, controllerName, targetName string
		var raw []byte
		var expires, created int64
		if err := rows.Scan(&id, &controller, &target, &raw, &status, &expires, &created, &controllerName, &targetName); err != nil {
			return nil, err
		}
		sessions = append(sessions, map[string]any{
			"sessionId": id, "controllerDeviceId": controller, "targetDeviceId": target,
			"controllerName": controllerName, "targetName": targetName,
			"permissions": scanRemotePermissions(raw), "status": status,
			"expiresAt": expires, "createdAt": created,
		})
	}
	return map[string]any{"sessions": sessions}, nil
}

func (c *requestContext) actRemoteSessionRevoke() (map[string]any, error) {
	if c.User == nil {
		return nil, badRequest("NOT_LOGGED_IN", "请先登录")
	}
	id := strings.TrimSpace(stringArg(c.Body, "sessionId"))
	if id == "" {
		return nil, badRequest("BAD_ARG", "缺少 sessionId")
	}
	_, err := c.App.db.Exec(c.Ctx, `
		UPDATE remote_sessions SET status='revoked', revoked_at=$1
		WHERE id=$2 AND user_id=$3 AND status='active'
	`, nowMillis(), id, c.User.ID)
	if err != nil {
		return nil, err
	}
	_, _ = c.App.db.Exec(c.Ctx, `
		UPDATE remote_commands SET status='failed', error='SESSION_REVOKED', finished_at=$1
		WHERE session_id=$2 AND status IN ('pending','delivered','running')
	`, nowMillis(), id)
	return map[string]any{}, nil
}

func (c *requestContext) actRemoteCommandSend() (map[string]any, error) {
	if c.User == nil {
		return nil, badRequest("NOT_LOGGED_IN", "请先登录")
	}
	sessionID := strings.TrimSpace(stringArg(c.Body, "sessionId"))
	commandType := strings.TrimSpace(stringArg(c.Body, "type"))
	requestID := strings.TrimSpace(stringArg(c.Body, "requestId"))
	if sessionID == "" || commandType == "" {
		return nil, badRequest("BAD_ARG", "缺少 sessionId 或 type")
	}
	required, ok := remoteCommandTypes[commandType]
	if !ok {
		return nil, badRequest("UNKNOWN_COMMAND", "未知命令："+commandType)
	}
	var controllerID, targetID string
	var rawPerms []byte
	var expires int64
	var status string
	err := c.App.db.QueryRow(c.Ctx, `
		SELECT controller_device_id, target_device_id, permissions, expires_at, status
		FROM remote_sessions WHERE id=$1 AND user_id=$2
	`, sessionID, c.User.ID).Scan(&controllerID, &targetID, &rawPerms, &expires, &status)
	if err != nil || status != "active" || expires < nowMillis() {
		return nil, badRequest("SESSION_INVALID", "远程会话无效或已过期")
	}
	if controllerID != strings.TrimSpace(stringArg(c.Body, "controllerDeviceId")) {
		return nil, badRequest("FORBIDDEN", "当前设备不是该会话的控制端")
	}
	perms := scanRemotePermissions(rawPerms)
	if !hasRemotePermission(perms, required) {
		return nil, badRequest("NO_PERMISSION", "该会话没有此操作权限")
	}
	if requestID == "" {
		requestID = newID("req")
	}
	if len(requestID) > 128 {
		return nil, badRequest("BAD_ARG", "requestId 过长")
	}
	payload := rawArg(c.Body, "payload")
	if len(payload) == 0 {
		payload = []byte("{}")
	}
	now := nowMillis()
	commandID := newID("cmd")
	result, err := c.App.db.Exec(c.Ctx, `
		INSERT INTO remote_commands (id,request_id,session_id,target_device_id,type,payload,status,created_at,expires_at)
		VALUES ($1,$2,$3,$4,$5,$6,'pending',$7,$8)
		ON CONFLICT (session_id, request_id) WHERE request_id <> '' DO NOTHING
	`, commandID, requestID, sessionID, targetID, commandType, payload, now, now+int64(remoteCommandTTL/time.Millisecond))
	if err != nil {
		return nil, err
	}
	if result.RowsAffected() == 0 {
		var existing string
		_ = c.App.db.QueryRow(c.Ctx, `SELECT id FROM remote_commands WHERE session_id=$1 AND request_id=$2`, sessionID, requestID).Scan(&existing)
		return map[string]any{"commandId": existing, "duplicate": true}, nil
	}
	return map[string]any{"commandId": commandID, "requestId": requestID, "targetDeviceId": targetID}, nil
}

func (c *requestContext) actRemoteCommandPoll() (map[string]any, error) {
	if c.User == nil {
		return nil, badRequest("NOT_LOGGED_IN", "请先登录")
	}
	deviceID := strings.TrimSpace(stringArg(c.Body, "deviceId"))
	if deviceID == "" {
		return nil, badRequest("BAD_ARG", "缺少 deviceId")
	}
	now := nowMillis()
	_, _ = c.App.db.Exec(c.Ctx, `
		UPDATE remote_devices SET last_seen_at=$1, updated_at=$1 WHERE id=$2 AND user_id=$3
	`, now, deviceID, c.User.ID)
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()
	rows, err := tx.Query(c.Ctx, `
		SELECT c.id, c.request_id, c.session_id, c.type, c.payload, c.created_at, c.attempts
		FROM remote_commands c
		JOIN remote_sessions s ON s.id=c.session_id
		WHERE c.target_device_id=$1 AND s.user_id=$2 AND c.status IN ('pending','delivered','running')
		  AND c.expires_at >= $3 AND s.status='active' AND s.expires_at >= $3
		ORDER BY c.created_at ASC LIMIT 50
		FOR UPDATE OF c SKIP LOCKED
	`, deviceID, c.User.ID, now)
	if err != nil {
		return nil, err
	}
	type pending struct {
		id, requestID, sessionID, commandType string
		payload                               []byte
		createdAt                             int64
		attempts                              int
	}
	commands := []pending{}
	for rows.Next() {
		var item pending
		if err := rows.Scan(&item.id, &item.requestID, &item.sessionID, &item.commandType, &item.payload, &item.createdAt, &item.attempts); err != nil {
			rows.Close()
			return nil, err
		}
		commands = append(commands, item)
	}
	rows.Close()
	out := []map[string]any{}
	for _, item := range commands {
		if item.attempts >= 3 {
			_, _ = tx.Exec(c.Ctx, `UPDATE remote_commands SET status='failed', error='TOO_MANY_ATTEMPTS', finished_at=$1 WHERE id=$2`, now, item.id)
			continue
		}
		if _, err := tx.Exec(c.Ctx, `UPDATE remote_commands SET status='delivered', attempts=attempts+1, delivered_at=$1 WHERE id=$2`, now, item.id); err != nil {
			continue
		}
		out = append(out, map[string]any{
			"commandId": item.id, "requestId": item.requestID, "sessionId": item.sessionID,
			"type": item.commandType, "payload": jsonAny(item.payload, map[string]any{}),
			"createdAt": item.createdAt,
		})
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return nil, err
	}
	return map[string]any{"commands": out, "serverTime": now}, nil
}

func (c *requestContext) actRemoteCommandAck() (map[string]any, error) {
	return c.remoteCommandStatus("running", "")
}

func (c *requestContext) actRemoteCommandResult() (map[string]any, error) {
	status := strings.TrimSpace(stringArg(c.Body, "status"))
	if status != "done" && status != "failed" && status != "canceled" {
		status = "done"
	}
	return c.remoteCommandStatus(status, stringArg(c.Body, "error"))
}

func (c *requestContext) remoteCommandStatus(status, failure string) (map[string]any, error) {
	if c.User == nil {
		return nil, badRequest("NOT_LOGGED_IN", "请先登录")
	}
	commandID := strings.TrimSpace(stringArg(c.Body, "commandId"))
	deviceID := strings.TrimSpace(stringArg(c.Body, "deviceId"))
	if commandID == "" || deviceID == "" {
		return nil, badRequest("BAD_ARG", "缺少 commandId 或 deviceId")
	}
	result := rawOrNull(c.Body, "result")
	if result == nil {
		result = []byte("{}")
	}
	if len(failure) > 500 {
		failure = failure[:500]
	}
	if status != "failed" && status != "canceled" {
		failure = ""
	}
	now := nowMillis()
	tag, err := c.App.db.Exec(c.Ctx, `
		UPDATE remote_commands c SET status=$1, result=$2, error=$3, finished_at=$4
		FROM remote_sessions s
		WHERE c.id=$5 AND c.target_device_id=$6 AND c.session_id=s.id AND s.user_id=$7
		  AND c.status IN ('delivered','running')
	`, status, result, failure, now, commandID, deviceID, c.User.ID)
	if err != nil {
		return nil, err
	}
	if tag.RowsAffected() == 0 {
		return map[string]any{"ignored": true}, nil
	}
	return map[string]any{"commandId": commandID, "status": status}, nil
}

func (c *requestContext) actRemoteCommandWait() (map[string]any, error) {
	if c.User == nil {
		return nil, badRequest("NOT_LOGGED_IN", "请先登录")
	}
	sessionID := strings.TrimSpace(stringArg(c.Body, "sessionId"))
	requestID := strings.TrimSpace(stringArg(c.Body, "requestId"))
	if sessionID == "" || requestID == "" {
		return nil, badRequest("BAD_ARG", "缺少 sessionId 或 requestId")
	}
	var id, status string
	var rawResult []byte
	var failure string
	err := c.App.db.QueryRow(c.Ctx, `
		SELECT c.id, c.status, COALESCE(c.result,'{}'::jsonb), COALESCE(c.error,'')
		FROM remote_commands c
		JOIN remote_sessions s ON s.id=c.session_id
		WHERE c.session_id=$1 AND c.request_id=$2 AND s.user_id=$3
	`, sessionID, requestID, c.User.ID).Scan(&id, &status, &rawResult, &failure)
	if err != nil {
		return nil, badRequest("NOT_FOUND", "命令不存在")
	}
	return map[string]any{
		"commandId": id, "status": status,
		"result": jsonAny(rawResult, map[string]any{}), "error": failure,
	}, nil
}

func remoteCode() string {
	raw := newID("")
	if len(raw) > 6 {
		raw = raw[len(raw)-6:]
	}
	return strings.ToUpper(raw)
}

func (a *App) cleanupRemote(ctx context.Context) {
	now := nowMillis()
	_, _ = a.db.Exec(ctx, `DELETE FROM remote_pair_codes WHERE expires_at < $1 OR used_at IS NOT NULL`, now)
	_, _ = a.db.Exec(ctx, `DELETE FROM remote_commands WHERE expires_at < $1`, now)
	_, _ = a.db.Exec(ctx, `DELETE FROM remote_sessions WHERE expires_at < $1`, now)
	_, _ = a.db.Exec(ctx, `DELETE FROM remote_devices WHERE last_seen_at < $1`, now-int64(30*24*time.Hour/time.Millisecond))
}
