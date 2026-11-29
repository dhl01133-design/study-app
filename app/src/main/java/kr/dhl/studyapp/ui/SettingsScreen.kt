package kr.dhl.studyapp.ui

import kr.dhl.studyapp.brief.Fmt
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.mutableStateListOf
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kr.dhl.studyapp.data.Prefs
import kr.dhl.studyapp.data.Repo
import kr.dhl.studyapp.data.Store
import kr.dhl.studyapp.i18n.L
import kr.dhl.studyapp.i18n.tr
import kr.dhl.studyapp.notify.Notify
import kr.dhl.studyapp.wake.Wake
import kr.dhl.studyapp.update.UpdateState
import kr.dhl.studyapp.update.Updater
import kr.dhl.studyapp.widget.TodayWidget
import java.time.LocalDateTime

@SuppressLint("BatteryLife")
@Composable
fun SettingsScreen(repo: Repo, snackbar: SnackbarHostState) {
    val p = pal
    val prefs = repo.prefs
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme by Store.theme.collectAsState()
    val lang by Store.lang.collectAsState()
    var token by remember { mutableStateOf(prefs.todoistToken) }
    var github by remember { mutableStateOf(prefs.githubToken) }
    val update by Updater.state.collectAsState()
    var ics by remember { mutableStateOf(prefs.icsText) }
    var market by remember { mutableStateOf(prefs.marketUrl) }
    var brief by remember { mutableStateOf(prefs.briefingText) }
    var offsets by remember { mutableStateOf(prefs.offsetsText) }
    val wakeDays = remember {
        val parts = prefs.wakeDaysText.ifEmpty { List(7) { prefs.wakeText }.joinToString(",") }.split(',')
        mutableStateListOf(*Array(7) { parts.getOrNull(it) ?: "" })
    }
    var wakeDates by remember { mutableStateOf(prefs.wakeDatesText) }
    var wakeCount by remember { mutableStateOf(prefs.wakeCountText) }
    var onlyIcampus by remember { mutableStateOf(prefs.onlyIcampus) }

    fun saveAndSync() {
        prefs.todoistToken = token
        prefs.githubToken = github
        prefs.icsText = ics
        prefs.marketUrl = market
        prefs.briefingText = brief
        prefs.offsetsText = offsets
        prefs.wakeDaysText = wakeDays.joinToString(",") { it.trim() }
        prefs.wakeDatesText = wakeDates
        prefs.wakeCountText = wakeCount
        Wake.schedule(ctx)
        scope.launch {
            val s = runCatching { repo.sync() }.getOrNull()
            snackbar.showSnackbar(
                when {
                    s == null -> tr("동기화 실패", "Sync failed")
                    s.errors.isEmpty() -> tr("저장됨", "Saved") + (Wake.next(ctx)?.let { " · " + tr("기상 ", "wake-up ") + Fmt.day(it.toLocalDate()) + " " + "%02d:%02d".format(it.hour, it.minute) } ?: "")
                    else -> s.errors.first()
                },
            )
        }
    }

    fun setLanguage(mode: String) {
        prefs.langMode = mode
        L.apply(mode)
        Notify.channels(ctx)  // rename the channels in Android settings
        Store.lang.value = mode
        scope.launch { TodayWidget.refresh(ctx) }
    }

    fun setTheme(mode: String) {
        prefs.themeMode = mode
        Store.theme.value = mode
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
        focusedBorderColor = p.text, unfocusedBorderColor = p.line,
        focusedLabelColor = p.accent, unfocusedLabelColor = p.sub,
        focusedTextColor = p.text, unfocusedTextColor = p.text, cursorColor = p.accent,
    )
    val fieldShape = RoundedCornerShape(10.dp)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Text(tr("설정", "Settings"), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = p.text, modifier = Modifier.padding(top = 12.dp))

        Group(tr("화면", "Display")) {
            Text(tr("언어", "Language"), fontSize = 14.sp, color = p.sub, modifier = Modifier.padding(bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("en" to "English", "ko" to "한국어", "system" to tr("시스템", "System")).forEach { (k, label) ->
                    Pill(label, Modifier.weight(1f), selected = lang == k) { setLanguage(k) }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(tr("테마", "Theme"), fontSize = 14.sp, color = p.sub, modifier = Modifier.padding(bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("system" to tr("시스템", "System"), "light" to tr("라이트", "Light"), "dark" to tr("다크", "Dark")).forEach { (k, label) ->
                    Pill(label, Modifier.weight(1f), selected = theme == k) { setTheme(k) }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(tr("icampus만", "icampus only"), fontSize = 15.sp, color = p.text, modifier = Modifier.weight(1f))
                Switch(
                    onlyIcampus, { onlyIcampus = it; prefs.onlyIcampus = it },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = p.accent, checkedThumbColor = p.onAccent,
                        uncheckedTrackColor = p.bg, uncheckedBorderColor = p.faint, uncheckedThumbColor = p.faint,
                    ),
                )
            }
        }

        Group(tr("연결", "Connections")) {
            SecretField(token, { token = it }, tr("Todoist API 토큰", "Todoist API token"), fieldColors, fieldShape, expectedLength = 40)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                ics, { ics = it }, Modifier.fillMaxWidth(),
                label = { Text(tr("캘린더 iCal 주소", "Calendar iCal URL")) }, minLines = 2,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), colors = fieldColors, shape = fieldShape,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                market, { market = it }, Modifier.fillMaxWidth(),
                label = { Text("markets.json") }, singleLine = true, colors = fieldColors, shape = fieldShape,
            )
        }

        Group(tr("알림", "Notifications")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(brief, { brief = it }, Modifier.weight(1f), label = { Text(tr("브리핑", "Briefing")) }, singleLine = true, colors = fieldColors, shape = fieldShape)
                OutlinedTextField(offsets, { offsets = it }, Modifier.weight(1f), label = { Text(tr("알람 (시간 전)", "Alarms (h before)")) }, singleLine = true, colors = fieldColors, shape = fieldShape)
            }
            Spacer(Modifier.height(10.dp))
            Text(tr("기상", "Wake-up"), fontSize = 13.sp, color = p.sub, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
            val dayNames = if (L.en) listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") else listOf("월", "화", "수", "목", "금", "토", "일")
            for (row in listOf(0..3, 4..7)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in row) {
                        if (i < 7) {
                            OutlinedTextField(
                                wakeDays[i], { wakeDays[i] = it }, Modifier.weight(1f),
                                label = { Text(dayNames[i]) }, singleLine = true, colors = fieldColors, shape = fieldShape,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = TextStyle(fontSize = 14.sp),
                            )
                        } else {
                            OutlinedTextField(
                                wakeCount, { wakeCount = it }, Modifier.weight(1f),
                                label = { Text(tr("문제", "Qs")) }, singleLine = true, colors = fieldColors, shape = fieldShape,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = TextStyle(fontSize = 14.sp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            OutlinedTextField(
                wakeDates, { wakeDates = it }, Modifier.fillMaxWidth(),
                label = { Text(tr("날짜별", "Dates")) }, placeholder = { Text("12/24 off\n12/26 06:30", color = p.faint) },
                minLines = 2, colors = fieldColors, shape = fieldShape,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(tr("브리핑 테스트", "Test briefing"), Modifier.weight(1f)) { Notify.briefing(ctx, Store.snapshot.value) }
                Pill(tr("알람 테스트", "Test alarm"), Modifier.weight(1f)) {
                    Notify.deadline(ctx, 999, tr("테스트", "Test"), tr("마감 알람 소리 확인", "Checking the alarm sound"), LocalDateTime.now().plusHours(1), emptyList())
                }
            }
            Spacer(Modifier.height(6.dp))
            Pill(tr("기상 알람 테스트", "Test wake-up"), Modifier.fillMaxWidth()) {
                prefs.wakeCountText = wakeCount
                Wake.ringNow(ctx)
            }
            val pm = ctx.getSystemService(PowerManager::class.java)
            if (pm != null && !pm.isIgnoringBatteryOptimizations(ctx.packageName)) {
                Spacer(Modifier.height(6.dp))
                Pill(tr("배터리 최적화 제외", "Ignore battery optimization"), Modifier.fillMaxWidth()) {
                    runCatching {
                        ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName)))
                    }
                }
            }
        }

        Group(tr("업데이트", "Updates")) {
            SecretField(github, { github = it }, tr("GitHub 토큰", "GitHub token"), fieldColors, fieldShape)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("build ${Updater.currentBuild(ctx)}", fontSize = 15.sp, color = p.sub, modifier = Modifier.weight(1f))
                Pill(tr("확인", "Check"), Modifier.width(96.dp)) {
                    prefs.githubToken = github
                    scope.launch { Updater.check(ctx, prefs.githubToken, force = true) }
                }
            }
            if (update != UpdateState.Idle) {
                Spacer(Modifier.height(10.dp))
                UpdateStatus(update, prefs)
            }
        }

        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(p.accent)
                .clickable(onClick = ::saveAndSync)
                .padding(vertical = 15.dp),
            contentAlignment = Alignment.Center,
        ) { Text(tr("저장", "Save"), color = p.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    val p = pal
    Column(Modifier.fillMaxWidth()) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.sub, modifier = Modifier.padding(bottom = 10.dp))
        content()
    }
}

/** Password-style field with a show/hide toggle; warns when the cleaned token isn't [expectedLength] long. */
@Composable
private fun SecretField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    colors: TextFieldColors,
    shape: Shape,
    expectedLength: Int? = null,
) {
    var shown by remember { mutableStateOf(false) }
    val n = Prefs.cleanToken(value).length
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(),
        label = { Text(label) }, singleLine = true,
        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            Text(
                if (shown) tr("숨기기", "Hide") else tr("보기", "Show"), fontSize = 13.sp, color = pal.sub,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { shown = !shown }.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        },
        supportingText = if (expectedLength != null && n != 0 && n != expectedLength) {
            { Text(tr("${expectedLength}자여야 해요 (지금 ${n}자)", "Should be $expectedLength characters (now $n)"), color = pal.danger) }
        } else null,
        colors = colors, shape = shape,
    )
}
