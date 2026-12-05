package com.pocketagent.app.ui.screens.im

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.app.ui.components.ImColors
import com.pocketagent.app.ui.components.imAvatarBrushColors

/**
 * 社交账号的登录 / 注册页。
 *
 * 之前是「谁打开谁自动生成一个随机账号」，换个设备就换个人；
 * 现在改成账号 + 密码：注册一次，之后登录态存在本地，换手机用同一账号登录回来。
 */
@Composable
fun SocialAuthScreen(viewModel: SocialViewModel) {
    val busy by viewModel.authBusy.collectAsStateWithLifecycle()

    var register by remember { mutableStateOf(false) }
    var account by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var nickName by remember { mutableStateOf("") }
    var reveal by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit() {
        error = null
        val acc = account.trim()
        if (acc.isBlank()) {
            error = "请输入账号"
            return
        }
        if (password.length < 6) {
            error = "密码至少 6 位"
            return
        }
        if (register) {
            viewModel.signup(acc, password, nickName.trim()) { message ->
                error = message
            }
        } else {
            viewModel.login(acc, password) { message ->
                error = message
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ImColors.surface)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp)
    ) {
        Spacer(Modifier.height(72.dp))

        // 标识
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(imAvatarBrushColors(5))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.ChatBubbleOutline,
                contentDescription = null,
                tint = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.size(32.dp)
            )
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = if (register) "注册账号" else "登录",
            color = ImColors.text,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (register) "注册后好友和聊天记录都跟这个账号走" else "用账号密码登录，好友和消息都在",
            color = ImColors.textMuted,
            fontSize = 13.sp
        )

        Spacer(Modifier.height(28.dp))

        AuthField(
            value = account,
            onValueChange = { account = it.trim() },
            label = "账号",
            hint = "3-24 位字母、数字、下划线，或用手机号",
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Next
        )

        Spacer(Modifier.height(14.dp))

        AuthField(
            value = password,
            onValueChange = { password = it },
            label = "密码",
            hint = "至少 6 位",
            keyboardType = KeyboardType.Password,
            imeAction = if (register) ImeAction.Next else ImeAction.Done,
            visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
            trailing = {
                IconButton(onClick = { reveal = !reveal }, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = if (reveal) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (reveal) "隐藏密码" else "显示密码",
                        tint = ImColors.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            onDone = { submit() }
        )

        if (register) {
            Spacer(Modifier.height(14.dp))
            AuthField(
                value = nickName,
                onValueChange = { nickName = it },
                label = "昵称",
                hint = "别人看到的名字，不填就用账号",
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
                onDone = { submit() }
            )
        }

        if (error != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = error.orEmpty(),
                color = ImColors.iconRed,
                fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Start
            )
        }

        Spacer(Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (busy) ImColors.press else ImColors.green)
                .clickable(enabled = !busy) { submit() },
            contentAlignment = Alignment.Center
        ) {
            if (busy) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = ImColors.greenText
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("处理中…", color = ImColors.textSub, fontSize = 15.sp)
                }
            } else {
                Text(
                    text = if (register) "注册并登录" else "登录",
                    color = androidx.compose.ui.graphics.Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            TextButton(
                onClick = {
                    register = !register
                    error = null
                },
                enabled = !busy
            ) {
                Text(
                    text = if (register) "已有账号？去登录" else "还没有账号？去注册",
                    color = ImColors.link,
                    fontSize = 14.sp
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = "账号只存在你自己的 CloudBase 环境里，密码用随机盐 + scrypt 摘要存储，不存明文。",
            color = ImColors.textMuted,
            fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    hint: String,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
    onDone: () -> Unit = {}
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label, fontSize = 13.sp) },
        placeholder = { Text(hint, fontSize = 13.sp, color = ImColors.textMuted) },
        shape = RoundedCornerShape(8.dp),
        visualTransformation = visualTransformation,
        trailingIcon = trailing,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
            onDone = { onDone() },
            onNext = {},
            onGo = { onDone() }
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ImColors.green,
            unfocusedBorderColor = ImColors.hairline,
            cursorColor = ImColors.green,
            focusedLabelColor = ImColors.greenText,
            unfocusedLabelColor = ImColors.textMuted,
            focusedTextColor = ImColors.text,
            unfocusedTextColor = ImColors.text
        )
    )
}
