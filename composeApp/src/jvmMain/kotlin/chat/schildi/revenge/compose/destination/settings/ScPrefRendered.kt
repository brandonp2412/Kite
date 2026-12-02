package chat.schildi.revenge.compose.destination.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import chat.schildi.lib.preferences.AbstractScPref
import chat.schildi.revenge.preferences.LocalScPreferencesStore
import chat.schildi.lib.preferences.ScBoolPref
import chat.schildi.lib.preferences.ScFloatPref
import chat.schildi.lib.preferences.ScIntPref
import chat.schildi.lib.preferences.ScListPref
import chat.schildi.lib.preferences.ScPref
import chat.schildi.lib.preferences.ScPrefCategory
import chat.schildi.lib.preferences.ScPrefCollection
import chat.schildi.lib.preferences.ScPrefContainer
import chat.schildi.lib.preferences.ScPrefScreen
import chat.schildi.lib.preferences.ScStringListPref
import chat.schildi.lib.preferences.ScViewOnlyPref
import chat.schildi.revenge.preferences.value
import chat.schildi.theme.scExposures
import chat.schildi.revenge.Destination
import chat.schildi.revenge.Dimens
import chat.schildi.revenge.actions.FocusRole
import chat.schildi.revenge.actions.InteractionAction
import chat.schildi.revenge.compose.components.ContextMenuActionEntry
import chat.schildi.revenge.compose.components.ContextMenuDecoration
import chat.schildi.revenge.compose.components.WithContextMenu
import chat.schildi.revenge.compose.components.keyboardShortcutFromIndex
import chat.schildi.revenge.compose.focus.keyFocusable
import chat.schildi.revenge.compose.focus.rememberFocusId
import chat.schildi.revenge.config.keybindings.Action
import chat.schildi.revenge.database.revengeDatabase
import co.touchlab.kermit.Logger
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import shire.res.generated.resources.Res
import shire.res.generated.resources.pref_push_registrations_endpoint_hidden
import shire.res.generated.resources.pref_push_registrations_info_none
import shire.res.generated.resources.pref_push_registrations_info_summary
import kotlin.math.roundToInt

fun LazyListScope.renderPref(
    pref: AbstractScPref,
    isRenderedRoot: Boolean = true,
    isFirst: Boolean = true,
    renderPrefScreenInline: Boolean = false,
) {
    when (pref) {
        is ScPref<*> -> {
            item(key = pref.sKey) {
                pref.AutoRendered()
            }
        }
        is ScViewOnlyPref -> {
            item {
                ScPrefCategoryHeader(
                    title = stringResource(pref.titleRes),
                    isFirst = isFirst,
                )
            }
            item(key = pref.kind.name) {
                pref.Rendered()
            }
        }
        is ScPrefContainer -> {
            if (!isRenderedRoot) {
                when (pref) {
                    is ScPrefCategory -> {
                        item {
                            ScPrefCategoryHeader(
                                title = stringResource(pref.titleRes),
                                isFirst = isFirst,
                            )
                        }
                    }
                    is ScPrefScreen -> {
                        item {
                            if (renderPrefScreenInline) {
                                ScPrefCategoryHeader(
                                    title = stringResource(pref.titleRes),
                                    isFirst = isFirst,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            } else {
                                pref.Rendered()
                            }
                        }
                    }
                    is ScPrefCollection -> {}
                }
            }
            if (renderPrefScreenInline || isRenderedRoot || pref !is ScPrefScreen) {
                pref.prefs.forEachIndexed { index, childPref ->
                    renderPref(
                        childPref,
                        isFirst = index == 0,
                        isRenderedRoot = false,
                        renderPrefScreenInline = renderPrefScreenInline,
                    )
                }
            }
        }
    }
}

@Composable
fun <T>ScPref<T>.AutoRendered() {
    when (this) {
        is ScBoolPref -> Rendered()
        is ScFloatPref -> Rendered()
        is ScIntPref -> Rendered()
        is ScStringListPref -> Rendered()
    }
}

@Composable
fun ScPrefScreen.Rendered() {
    ScPrefLayout(
        title = stringResource(titleRes),
        secondaryText = summaryRes?.let { stringResource(it) },
        clickAction = {
            InteractionAction.Navigate {
                Destination.SettingsPane(sKey)
            }
        }
    )
}

@Composable
private fun <T>ScPref<T>.persistSettingValue(): (T) -> Unit {
    val scope = rememberCoroutineScope()
    return { value ->
        scope.launch {
            LocalScPreferencesStore.current.setSetting(this@persistSettingValue, value)
        }
    }
}

@Composable
fun ScPref<Boolean>.Rendered() {
    val onCheckedChange = persistSettingValue()
    val accent = MaterialTheme.scExposures.accentColor
    val onAccent = MaterialTheme.scExposures.colorOnAccent
    ScPrefLayout(
        clickAction = {
            InteractionAction.Invoke {
                onCheckedChange(!it)
                true
            }
        }
    ) { value, enabled ->
        Switch(
            checked = value,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedTrackColor = accent,
                checkedBorderColor = accent,
                checkedThumbColor = onAccent,
            ),
        )
    }
}

@Composable
fun <T> ScPref<T>.RenderedWithTextField() {
    ScPrefLayout { value, enabled ->
        var textFieldValue by remember { mutableStateOf(value.toString()) }
        var isError by remember { mutableStateOf(false) }
        val persistValue = persistSettingValue()
        OutlinedTextField(
            value = textFieldValue,
            onValueChange = {
                textFieldValue = it
                val parsed = parseType(it)
                if (parsed == null) {
                    isError = true
                } else {
                    isError = false
                    persistValue(parsed)
                }
            },
            isError = isError,
            enabled = enabled,
            modifier = Modifier.keyFocusable(
                role = FocusRole.TEXT_FIELD_SINGLE_LINE,
            ),
            singleLine = true,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScIntPref.Rendered() {
    val persist = persistSettingValue()
    val accent = MaterialTheme.scExposures.accentColor
    val sliderColors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
    ScPrefLayout(
        secondaryContent = { persistedValue, enabled ->
            Row(
                horizontalArrangement = Dimens.horizontalArrangementSmall,
                verticalAlignment = Alignment.CenterVertically
            ) {
                var value by remember(persistedValue) { mutableIntStateOf(persistedValue) }
                Text(
                    value.toString(),
                    modifier = Modifier.widthIn(min = 64.dp),
                )
                Slider(
                    value = value.toFloat(),
                    onValueChange = {
                        if (allowLiveSliderChange) {
                            persist(it.roundToInt())
                        } else {
                            value = it.roundToInt()
                        }
                    },
                    onValueChangeFinished = { persist(value) }.takeIf { !allowLiveSliderChange },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = enabled,
                    colors = sliderColors,
                    valueRange = minValue.toFloat()..maxValue.toFloat(),
                    steps = (maxValue - minValue) / stepSize - 1,
                    track = { SliderDefaults.Track(sliderState = it, colors = sliderColors, drawTick = { _, _ -> }, drawStopIndicator = {}) },
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScFloatPref.Rendered() {
    val persist = persistSettingValue()
    val accent = MaterialTheme.scExposures.accentColor
    val sliderColors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
    ScPrefLayout(
        secondaryContent = { persistedValue, enabled ->
            Row(
                horizontalArrangement = Dimens.horizontalArrangementSmall,
                verticalAlignment = Alignment.CenterVertically
            ) {
                var value by remember(persistedValue) { mutableFloatStateOf(persistedValue) }
                Text(
                    String.format(stringFormat, value),
                    modifier = Modifier.widthIn(min = 64.dp),
                )
                Slider(
                    value = value,
                    onValueChange = {
                        if (allowLiveSliderChange) {
                            persist(it)
                        } else {
                            value = it
                        }
                    },
                    onValueChangeFinished = { persist(value) }.takeIf { !allowLiveSliderChange },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = enabled,
                    colors = sliderColors,
                    valueRange = minValue..maxValue,
                    steps = ((maxValue - minValue) / stepSize).roundToInt() - 1,
                    track = { SliderDefaults.Track(sliderState = it, colors = sliderColors, drawTick = { _, _ -> }, drawStopIndicator = {}) },
                )
            }
        },
    )
}

@Composable
fun <T> ScListPref<T>.Rendered() {
    val focusId = rememberFocusId()
    val currentValue = value()
    WithContextMenu(
        focusId = focusId,
        entries = remember(items, currentValue) {
            items.mapIndexed { index, item ->
                ContextMenuActionEntry(
                    title = item.name,
                    action = Action.Global.SetSetting,
                    actionArgs = persistentListOf(sKey, item.value.toString()),
                    decoration = if (currentValue == item.value) ContextMenuDecoration.CheckMark else null,
                    keyboardShortcut = index.keyboardShortcutFromIndex(),
                )
            }.toPersistentList()
        },
    ) { openContextMenu ->
        ScPrefLayout(
            focusId = focusId,
            valueToString = { value ->
                val item = items.find { it.value == value }
                if (item == null) {
                    Logger.withTag("ScListPref.Rendered").e("Failed to look up item name for value $value")
                    value.toString()
                } else {
                    item.name.render()
                }
            },
            selectionAsSummary = true,
            clickAction = { openContextMenu },
        )
    }
}


@Composable
fun ScViewOnlyPref.Rendered() {
    when (kind) {
        ScViewOnlyPref.Kind.PUSH_REGISTRATIONS -> {
            val registrations = revengeDatabase.pushNotificationDao().followPushRegistrations()
                .collectAsState(null).value
            if (registrations == null || registrations.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (registrations == null) {
                            LinearProgressIndicator(modifier = Modifier.widthIn(max = 160.dp))
                        } else {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    Icons.Default.NotificationsOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    stringResource(Res.string.pref_push_registrations_info_none),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            } else {
                Column {
                    registrations.forEach { registration ->
                        ScPrefLayout(
                            title = registration.sessionId,
                            secondaryText = stringResource(
                                Res.string.pref_push_registrations_info_summary,
                                if (registration.endpoint == null) "" else stringResource(Res.string.pref_push_registrations_endpoint_hidden),
                                registration.gateway ?: "",
                                registration.homeserverRegistered.toString(),
                            )
                        )
                    }
                }
            }
        }
    }
}
