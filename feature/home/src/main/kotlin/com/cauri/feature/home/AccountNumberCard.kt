package com.cauri.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cauri.core.capture.signal.AccountNumberChoice
import com.cauri.core.design.theme.CauriRadius
import com.cauri.core.design.theme.CauriSpacing
import com.cauri.core.design.theme.CauriTheme
import io.github.krawist.design.glass.GlassSurface

private val ButtonHeight = 44.dp

/**
 * « Lequel est ton compte UBA ? »: the messages of the account's bank write several numbers; one button per number,
 * [onNumber] with the one tapped. The others are offered to follow afterwards, each on its own.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccountNumberCard(choice: AccountNumberChoice, onNumber: (String) -> Unit) {
    val palette = CauriTheme.palette
    GlassSurface(shape = RoundedCornerShape(CauriRadius.hero), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(CauriSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(CauriSpacing.s),
        ) {
            Text(
                text = stringResource(R.string.home_account_label),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.accentText,
            )
            Text(
                text = stringResource(R.string.home_account_number_title, choice.account.name),
                style = MaterialTheme.typography.titleLarge,
                color = palette.ink,
            )
            Text(
                text = stringResource(R.string.home_account_number_text, choice.account.name),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
            )
            FlowRow(
                modifier = Modifier.padding(top = CauriSpacing.s),
                horizontalArrangement = Arrangement.spacedBy(CauriSpacing.s),
                verticalArrangement = Arrangement.spacedBy(CauriSpacing.s),
            ) {
                choice.numbers.forEach { number ->
                    Button(
                        onClick = { onNumber(number) },
                        modifier = Modifier.height(ButtonHeight),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accentSoft,
                            contentColor = palette.accentText,
                        ),
                    ) {
                        Text(text = number, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
