package com.gitpusher.app

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Buttons and fields of the Sky design. They keep the names of the Material ones, so every screen uses them:
 * pill buttons 54dp tall with bold text, and filled fields with soft corners and no underline.
 */

private val pill = RoundedCornerShape(26.dp)

/** The thin edge around buttons and fields. */
@Composable
private fun edge() = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))

@Composable
private fun ButtonText(content: @Composable RowScope.() -> Unit): @Composable RowScope.() -> Unit = {
    ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold)) { content() }
}

@Composable
fun Button(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = pill,
    colors: ButtonColors = ButtonDefaults.buttonColors(
        disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.40f),
    ),
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp), content: @Composable RowScope.() -> Unit,
) = androidx.compose.material3.Button(
    onClick, modifier.defaultMinSize(minHeight = 52.dp), enabled, shape, colors, contentPadding = contentPadding, content = ButtonText(content),
)

@Composable
fun FilledTonalButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = pill,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(
        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), contentColor = MaterialTheme.colorScheme.primary,
        disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f), disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    ),
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp), content: @Composable RowScope.() -> Unit,
) = androidx.compose.material3.FilledTonalButton(
    onClick, modifier.defaultMinSize(minHeight = 52.dp), enabled, shape, colors, border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 0.28f else 0.10f)), contentPadding = contentPadding, content = ButtonText(content),
)

@Composable
fun OutlinedButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = pill,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp), content: @Composable RowScope.() -> Unit,
) = androidx.compose.material3.OutlinedButton(
    onClick, modifier.defaultMinSize(minHeight = 52.dp), enabled, shape, colors,
    border = edge(), contentPadding = contentPadding, content = ButtonText(content),
)

@Composable
fun OutlinedTextField(
    value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    label: (@Composable () -> Unit)? = null, placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null, trailingIcon: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null, suffix: (@Composable () -> Unit)? = null,
    isError: Boolean = false, visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default, keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false, maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE, minLines: Int = 1,
    shape: Shape = RoundedCornerShape(22.dp), colors: TextFieldColors = skyFieldColors(),
) = androidx.compose.material3.TextField(
    value = value, onValueChange = onValueChange,
    modifier = modifier.border(1.dp, if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary.copy(alpha = 0.32f), shape), enabled = enabled, readOnly = readOnly, textStyle = textStyle,
    label = label, placeholder = placeholder, leadingIcon = leadingIcon, trailingIcon = trailingIcon, prefix = prefix, suffix = suffix,
    isError = isError, visualTransformation = visualTransformation, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
    singleLine = singleLine, maxLines = maxLines, minLines = minLines, shape = shape, colors = colors,
)

/** Filled with the field colour, no underline. */
@Composable
fun skyFieldColors(): TextFieldColors {
    val scheme = MaterialTheme.colorScheme
    val none = Color.Transparent
    val field = scheme.surfaceVariant.copy(alpha = 0.55f)
    return TextFieldDefaults.colors(
        focusedContainerColor = field, unfocusedContainerColor = field, disabledContainerColor = field,
        errorContainerColor = lerp(field, scheme.error, 0.12f),
        focusedIndicatorColor = none, unfocusedIndicatorColor = none, disabledIndicatorColor = none, errorIndicatorColor = none,
        cursorColor = scheme.primary,
    )
}

/** A tile inside a glass card: see-through fill, a fine rim in the theme colour, soft corners. */
@Composable
fun Modifier.tile(shape: Shape = RoundedCornerShape(20.dp)): Modifier {
    val scheme = MaterialTheme.colorScheme
    return clip(shape).background(scheme.surfaceVariant.copy(alpha = 0.55f), shape).border(1.dp, scheme.primary.copy(alpha = 0.22f), shape)
}
