package app

import (
	"errors"
	"strings"

	"github.com/jackc/pgx/v5"
)

type identityVerification struct {
	ID           string
	UserID       string
	SchoolID     string
	SchoolName   string
	RealName     string
	Gender       string
	StudentNo    string
	Department   string
	CampusRole   string
	EnrollYear   int
	Note         string
	PhotoFileID  string
	Status       string
	ReviewReason string
	ReviewedBy   string
	ReviewedAt   int64
	CreatedAt    int64
	UpdatedAt    int64
	Account      string
	NickName     string
}

func (v identityVerification) json() map[string]any {
	return map[string]any{
		"id":           v.ID,
		"userId":       v.UserID,
		"schoolId":     v.SchoolID,
		"schoolName":   v.SchoolName,
		"realName":     v.RealName,
		"gender":       v.Gender,
		"studentNo":    v.StudentNo,
		"department":   v.Department,
		"campusRole":   v.CampusRole,
		"enrollYear":   v.EnrollYear,
		"note":         v.Note,
		"photoFileId":  v.PhotoFileID,
		"status":       v.Status,
		"reviewReason": v.ReviewReason,
		"reviewedAt":   v.ReviewedAt,
		"submittedAt":  v.CreatedAt,
		"updatedAt":    v.UpdatedAt,
		"account":      v.Account,
		"nickName":     v.NickName,
	}
}

const identityColumns = `v.id, v.user_id, v.school_id,
	COALESCE((SELECT s.name FROM schools s WHERE s.id = v.school_id), ''),
	v.real_name, v.gender, v.student_no, v.department, v.campus_role, v.enroll_year,
	v.note, v.photo_file_id, v.status, v.review_reason, v.reviewed_by, v.reviewed_at,
	v.created_at, v.updated_at`

func scanIdentity(row scanner, v *identityVerification) error {
	return row.Scan(
		&v.ID, &v.UserID, &v.SchoolID, &v.SchoolName,
		&v.RealName, &v.Gender, &v.StudentNo, &v.Department, &v.CampusRole, &v.EnrollYear,
		&v.Note, &v.PhotoFileID, &v.Status, &v.ReviewReason, &v.ReviewedBy, &v.ReviewedAt,
		&v.CreatedAt, &v.UpdatedAt,
	)
}

func (c *requestContext) latestIdentity(uid string) (*identityVerification, error) {
	row := c.App.db.QueryRow(c.Ctx, `
		SELECT `+identityColumns+`
		FROM identity_verifications v
		WHERE v.user_id = $1
		ORDER BY CASE v.status WHEN 'approved' THEN 0 WHEN 'pending' THEN 1 ELSE 2 END,
			v.created_at DESC
		LIMIT 1
	`, uid)
	var v identityVerification
	if err := scanIdentity(row, &v); err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return nil, nil
		}
		return nil, err
	}
	return &v, nil
}

func (c *requestContext) actIdentityStatus() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	v, err := c.latestIdentity(me.ID)
	if err != nil {
		return nil, err
	}
	if v == nil {
		return map[string]any{"verification": nil}, nil
	}
	return map[string]any{"verification": v.json()}, nil
}

func (c *requestContext) actIdentitySubmit() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	if me.SchoolID == "" {
		return nil, badRequest("NEED_SCHOOL", "请先绑定学校再提交身份认证")
	}
	if me.IdentityVerified {
		return nil, badRequest("ALREADY_VERIFIED", "你已完成身份认证")
	}
	realName := truncate(strings.TrimSpace(stringArg(c.Body, "realName")), 20)
	if len([]rune(realName)) < 2 {
		return nil, badRequest("EMPTY_NAME", "请填写真实姓名")
	}
	studentNo := truncate(strings.TrimSpace(stringArg(c.Body, "studentNo")), 40)
	if studentNo == "" {
		return nil, badRequest("EMPTY_STUDENT_NO", "请填写学号 / 证件号")
	}
	gender := strings.TrimSpace(stringArg(c.Body, "gender"))
	if gender != "男" && gender != "女" && gender != "" {
		gender = ""
	}
	department := truncate(strings.TrimSpace(stringArg(c.Body, "department")), 40)
	role := strings.TrimSpace(stringArg(c.Body, "campusRole"))
	switch role {
	case "学生", "教师", "教职工", "校友":
	default:
		role = "学生"
	}
	year := int(int64Arg(c.Body, "enrollYear"))
	if year != 0 && (year < 1950 || year > 2100) {
		year = 0
	}
	note := truncate(strings.TrimSpace(stringArg(c.Body, "note")), 200)
	photo := strings.TrimSpace(stringArg(c.Body, "photoFileId"))
	if photo == "" {
		return nil, badRequest("EMPTY_PHOTO", "请上传学生证 / 录取通知书照片")
	}
	mediaID := mediaIDFromURL(photo)
	if mediaID == "" {
		return nil, badRequest("BAD_PHOTO", "证件照片无效，请重新上传")
	}
	var owner string
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT owner_uid FROM media_files WHERE id = $1`, mediaID).Scan(&owner); err != nil {
		return nil, badRequest("BAD_PHOTO", "证件照片不存在，请重新上传")
	}
	if owner != me.ID {
		return nil, badRequest("BAD_PHOTO", "只能使用本人上传的证件照片")
	}
	var duplicate bool
	_ = c.App.db.QueryRow(c.Ctx, `
		SELECT EXISTS(
			SELECT 1 FROM identity_verifications
			WHERE school_id = $1 AND LOWER(student_no) = LOWER($2)
			  AND status = 'approved' AND user_id <> $3
		)
	`, me.SchoolID, studentNo, me.ID).Scan(&duplicate)
	if duplicate {
		return nil, badRequest("DUPLICATE_ID", "该证件已被其他账号认证")
	}
	now := nowMillis()
	var existingID, existingStatus string
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT id, status FROM identity_verifications WHERE user_id = $1 ORDER BY created_at DESC LIMIT 1`,
		me.ID).Scan(&existingID, &existingStatus)
	if existingStatus == "approved" {
		return nil, badRequest("ALREADY_VERIFIED", "你已完成身份认证")
	}
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()
	id := existingID
	if existingStatus == "pending" && existingID != "" {
		_, err = tx.Exec(c.Ctx, `
			UPDATE identity_verifications
			SET school_id=$1, real_name=$2, gender=$3, student_no=$4, department=$5,
				campus_role=$6, enroll_year=$7, note=$8, photo_file_id=$9, updated_at=$10
			WHERE id=$11
		`, me.SchoolID, realName, gender, studentNo, department, role, year, note, photo, now, existingID)
	} else {
		id = newID("idv")
		_, err = tx.Exec(c.Ctx, `
			INSERT INTO identity_verifications (
				id, user_id, school_id, real_name, gender, student_no, department,
				campus_role, enroll_year, note, photo_file_id, status, created_at, updated_at
			) VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,'pending',$12,$12)
		`, id, me.ID, me.SchoolID, realName, gender, studentNo, department, role, year, note, photo, now)
	}
	if err != nil {
		return nil, err
	}
	if _, err = tx.Exec(c.Ctx, `
		UPDATE users SET identity_status = 'pending', identity_verified = FALSE, updated_at = $1
		WHERE id = $2
	`, now, me.ID); err != nil {
		return nil, err
	}
	if err = tx.Commit(c.Ctx); err != nil {
		return nil, err
	}
	next, err := c.loadProfile(me.ID)
	if err != nil {
		return nil, err
	}
	return map[string]any{
		"verification": map[string]any{
			"id": id, "status": "pending", "schoolId": me.SchoolID,
			"realName": realName, "studentNo": studentNo, "department": department,
			"campusRole": role, "enrollYear": year, "submittedAt": now,
		},
		"profile": next.json(),
	}, nil
}

func (c *requestContext) actAdminIdentityList() (map[string]any, error) {
	if !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "需要管理员权限")
	}
	status := strings.TrimSpace(stringArg(c.Body, "status"))
	if status == "" {
		status = "pending"
	}
	limit := int(int64Arg(c.Body, "limit"))
	if limit <= 0 || limit > 200 {
		limit = 100
	}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT `+identityColumns+`, u.account, u.nick_name
		FROM identity_verifications v
		LEFT JOIN users u ON u.id = v.user_id
		WHERE ($1 = '' OR v.status = $1)
		ORDER BY v.created_at DESC
		LIMIT $2
	`, status, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []any{}
	for rows.Next() {
		var v identityVerification
		if err := rows.Scan(
			&v.ID, &v.UserID, &v.SchoolID, &v.SchoolName,
			&v.RealName, &v.Gender, &v.StudentNo, &v.Department, &v.CampusRole, &v.EnrollYear,
			&v.Note, &v.PhotoFileID, &v.Status, &v.ReviewReason, &v.ReviewedBy, &v.ReviewedAt,
			&v.CreatedAt, &v.UpdatedAt, &v.Account, &v.NickName,
		); err != nil {
			return nil, err
		}
		item := v.json()
		item["account"] = v.Account
		item["nickName"] = v.NickName
		out = append(out, item)
	}
	return map[string]any{"items": out}, nil
}

func (c *requestContext) actAdminIdentityResolve() (map[string]any, error) {
	if !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "需要管理员权限")
	}
	id := strings.TrimSpace(stringArg(c.Body, "verificationId"))
	approve := boolArg(c.Body, "approve")
	reason := truncate(strings.TrimSpace(stringArg(c.Body, "reason")), 200)
	var userID, schoolID, studentNo, department, status string
	if err := c.App.db.QueryRow(c.Ctx, `
		SELECT user_id, school_id, student_no, department, status
		FROM identity_verifications WHERE id = $1
	`, id).Scan(&userID, &schoolID, &studentNo, &department, &status); err != nil {
		return nil, badRequest("NO_VERIFICATION", "认证记录不存在")
	}
	if status != "pending" {
		return nil, badRequest("RESOLVED", "这条认证已经处理过了")
	}
	if approve {
		var duplicate bool
		_ = c.App.db.QueryRow(c.Ctx, `
			SELECT EXISTS(
				SELECT 1 FROM identity_verifications
				WHERE school_id = $1 AND LOWER(student_no) = LOWER($2)
				  AND status = 'approved' AND id <> $3
			)
		`, schoolID, studentNo, id).Scan(&duplicate)
		if duplicate {
			return nil, badRequest("DUPLICATE_ID", "该证件已被其他账号认证")
		}
	}
	now := nowMillis()
	nextStatus := "rejected"
	schoolVerified := false
	if approve {
		nextStatus = "approved"
		schoolVerified = true
	}
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()
	if _, err = tx.Exec(c.Ctx, `
		UPDATE identity_verifications
		SET status=$1, review_reason=$2, reviewed_by=$3, reviewed_at=$4, updated_at=$4
		WHERE id=$5
	`, nextStatus, reason, c.User.ID, now, id); err != nil {
		return nil, err
	}
	if approve {
		if _, err = tx.Exec(c.Ctx, `
			UPDATE users SET identity_status=$1, identity_verified=TRUE, school_verified=TRUE,
				department = CASE WHEN department = '' THEN $2 ELSE department END,
				updated_at=$3
			WHERE id=$4
		`, nextStatus, department, now, userID); err != nil {
			return nil, err
		}
	} else {
		if _, err = tx.Exec(c.Ctx, `
			UPDATE users SET identity_status=$1, identity_verified=FALSE,
				school_verified=$2, updated_at=$3
			WHERE id=$4
		`, nextStatus, schoolVerified, now, userID); err != nil {
			return nil, err
		}
	}
	if err = tx.Commit(c.Ctx); err != nil {
		return nil, err
	}
	return map[string]any{"ok": true, "status": nextStatus}, nil
}
