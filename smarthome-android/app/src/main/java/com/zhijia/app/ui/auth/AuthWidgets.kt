package com.zhijia.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhijia.app.R
import com.zhijia.app.ui.theme.CoShellAuthPageBackground
import com.zhijia.app.ui.theme.CoShellFieldFill
import com.zhijia.app.ui.theme.CoShellInkMuted
import com.zhijia.app.ui.theme.CoShellOnMint
import com.zhijia.app.ui.theme.ZhijiaButton
import com.zhijia.app.ui.theme.ZhijiaShapes
import com.zhijia.app.ui.theme.CoShellMint

/**
 * 登录 / 验证码 / 创建家庭页专用白底，不修改 [MaterialTheme.colorScheme.background] 全局灰底。
 */
fun Modifier.authFlowPageBackground(): Modifier = background(CoShellAuthPageBackground)

/**
 * CoShell 登录流程输入框色：浅灰填充、无底部指示条（用 [TextField] 而非 [OutlinedTextField]）。
 */
val AuthFieldColors: TextFieldColors
    @Composable
    get() = TextFieldDefaults.colors(
        focusedContainerColor = CoShellFieldFill,
        unfocusedContainerColor = CoShellFieldFill,
        disabledContainerColor = CoShellFieldFill.copy(alpha = 0.6f),
        errorContainerColor = CoShellFieldFill,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        errorIndicatorColor = Color.Transparent,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedPlaceholderColor = CoShellInkMuted,
        unfocusedPlaceholderColor = CoShellInkMuted,
        cursorColor = MaterialTheme.colorScheme.primary,
        errorCursorColor = MaterialTheme.colorScheme.error,
        focusedSupportingTextColor = CoShellInkMuted,
        unfocusedSupportingTextColor = CoShellInkMuted,
    )

/**
 * 左上角品牌行：薄荷绿方块标志 +「智家」，对齐 CoShell 登录页页眉，文案仍为智家而非 CoShell。
 */
@Composable
fun AuthBrandRow(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primary,
        ) {
            Icon(
                imageVector = Icons.Filled.Home,
                contentDescription = null,
                modifier = Modifier
                    .padding(7.dp)
                    .size(22.dp),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
        }
        Text(
            text = stringResource(R.string.welcome_title),
            modifier = Modifier.padding(start = 10.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

/** 登录流程大标题（粗体，近似 CoShell 的 SIGN IN 字重，内容为中文）。 */
@Composable
fun AuthFlowTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
    )
}

/**
 * 手机号 / 邮箱分段切换：一条浅灰圆角底，左右等宽；选中侧薄荷绿底 + 深色字，未选半透明 + 灰字。
 * 仅改视觉，[onPhoneSelected] / [onEmailSelected] 仍对应原来的 channel 切换。
 */
@Composable
fun AuthChannelSegment(
    phoneSelected: Boolean,
    onPhoneSelected: () -> Unit,
    onEmailSelected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val segmentShape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(ZhijiaShapes.small)
            .background(CoShellFieldFill)
            .padding(4.dp),
    ) {
        AuthSegmentHalf(
            text = stringResource(R.string.channel_phone),
            selected = phoneSelected,
            onClick = onPhoneSelected,
            shape = segmentShape,
            modifier = Modifier.weight(1f),
        )
        AuthSegmentHalf(
            text = stringResource(R.string.channel_email),
            selected = !phoneSelected,
            onClick = onEmailSelected,
            shape = segmentShape,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun AuthSegmentHalf(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                when {
                    selected -> CoShellMint
                    else -> Color.White.copy(alpha = 0.45f)
                },
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) CoShellOnMint else CoShellInkMuted,
        )
    }
}

/**
 * 设计稿式输入框：仅框内占位符、无浮动标签、无描边；字数等说明走 [supportingText] 显示在框下方。
 */
@Composable
fun AuthFilledTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    enabled: Boolean = true,
    isError: Boolean = false,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = placeholder,
        supportingText = supportingText,
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        enabled = enabled,
        isError = isError,
        shape = ZhijiaShapes.small,
        colors = AuthFieldColors,
        // 不传 label，只占位符在框内，避免浮动标签
    )
}

@Composable
fun InlineError(text: String?) {
    if (text.isNullOrBlank()) return
    Text(
        text = text,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
fun LoadingButton(
    label: String,
    loading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ZhijiaButton(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.fillMaxWidth(),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
            )
        } else {
            Text(label)
        }
    }
}

@Composable
fun FieldGap() {
    Spacer(Modifier.height(12.dp))
}