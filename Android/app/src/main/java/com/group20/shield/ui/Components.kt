package com.group20.shield.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.group20.shield.domain.AuthStep
import com.group20.shield.domain.Band
import com.group20.shield.domain.Explanation
import com.group20.shield.domain.RiskDecision

@Composable
fun ScreenTitle(text: String, subtitle: String? = null) {
    Column {
        Text(text, style = androidx.compose.material3.MaterialTheme.typography.headlineLarge)
        if (subtitle != null) {
            Spacer(Modifier.height(6.dp))
            Text(subtitle, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = ShieldColors.Text)
            }
            Spacer(Modifier.width(4.dp))
        }
        Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    color: Color = ShieldColors.Cyan,
    textColor: Color = ShieldColors.Midnight
) {
    Button(
        onClick = onClick,
        enabled = enabled && !busy,
        modifier = modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = textColor,
            disabledContainerColor = ShieldColors.CardRaised,
            disabledContentColor = ShieldColors.Muted
        )
    ) {
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = textColor,
                strokeWidth = 2.dp
            )
        } else {
            Text(text, fontSize = 16.sp)
        }
    }
}

@Composable
fun ShieldField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    supporting: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (isPassword && keyboardType == KeyboardType.Text) KeyboardType.Password else keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ShieldColors.Cyan,
            unfocusedBorderColor = ShieldColors.Divider,
            focusedLabelColor = ShieldColors.Cyan,
            unfocusedLabelColor = ShieldColors.Muted,
            focusedTextColor = ShieldColors.Text,
            unfocusedTextColor = ShieldColors.Text,
            cursorColor = ShieldColors.Cyan
        ),
        shape = RoundedCornerShape(12.dp),
        supportingText = supporting?.let { { Text(it, color = ShieldColors.Muted, fontSize = 12.sp) } }
    )
}

/**
 * Progress rail. Present on every multi-step flow (FR-07 / UR-02).
 */
@Composable
fun StepRail(steps: List<AuthStep>, current: AuthStep?) {
    val labels = mapOf(AuthStep.PASSWORD to "Password", AuthStep.CODE to "Code", AuthStep.BIOMETRIC to "Biometric")
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        steps.forEachIndexed { index, step ->
            val done = current != null && steps.indexOf(current) > index
            val active = step == current
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .background(
                            when {
                                done -> ShieldColors.Green
                                active -> ShieldColors.Cyan
                                else -> ShieldColors.CardRaised
                            },
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "${index + 1}",
                        fontSize = 11.sp,
                        color = if (done || active) ShieldColors.Midnight else ShieldColors.Muted
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    labels[step] ?: step.name,
                    fontSize = 12.sp,
                    color = if (active) ShieldColors.Text else ShieldColors.Muted
                )
            }
            if (index != steps.lastIndex) {
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(if (done) ShieldColors.Green else ShieldColors.Divider)
                )
                Spacer(Modifier.width(8.dp))
            }
        }
    }
}

@Composable
fun WhyRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Info, contentDescription = null, tint = ShieldColors.Cyan, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Why am I being asked?", color = ShieldColors.Cyan, fontSize = 14.sp)
    }
}

@Composable
fun InfoCard(
    title: String,
    body: String,
    icon: ImageVector? = null,
    accent: Color = ShieldColors.Card,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(accent, RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = ShieldColors.Cyan, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
            }
            Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(6.dp))
        Text(body, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun BandChip(band: Band) {
    val (color, label) = when (band) {
        Band.LOW -> ShieldColors.Green to "Low concern"
        Band.MEDIUM -> ShieldColors.Amber to "Medium concern"
        Band.HIGH -> ShieldColors.Red to "High concern"
    }
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.15f), RoundedCornerShape(999.dp))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(label, color = color, fontSize = 12.sp)
    }
}

@Composable
fun DecisionSummary(decision: RiskDecision) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BandChip(decision.band)
            Spacer(Modifier.width(8.dp))
            Text(Explanation.shortLabel(decision), fontSize = 13.sp, color = ShieldColors.Text)
        }
        Text(Explanation.summary(decision), style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(ShieldColors.Divider))
}
