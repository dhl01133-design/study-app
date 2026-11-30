package kr.dhl.studyapp.wake

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kr.dhl.studyapp.data.Prefs
import kr.dhl.studyapp.data.Store
import kr.dhl.studyapp.i18n.tr
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Box
import kr.dhl.studyapp.ui.AppTheme
import kr.dhl.studyapp.ui.pal

/** Shown over the lock screen while the wake-up alarm rings; solving the problems stops it. */
class WakeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        val prefs = Prefs(this)
        setContent {
            AppTheme(prefs.themeMode) {
                val ringing by Wake.ringing.collectAsState()
                LaunchedEffect(ringing) { if (!ringing) finish() }
                Quiz(prefs.wakeCount) { Wake.stop(this) }
            }
        }
    }
}

private val ProblemSaver = listSaver<Problem, Any>(
    save = { listOf(it.f, it.at, it.answer, it.df) },
    restore = { Problem(it[0] as String, it[1] as String, it[2] as Int, it[3] as String) },
)

@Composable
private fun Quiz(count: Int, onSolved: () -> Unit) {
    val p = pal
    var solved by rememberSaveable { mutableIntStateOf(0) }
    var problem by rememberSaveable(stateSaver = ProblemSaver) { mutableStateOf(Problems.next()) }
    var input by rememberSaveable { mutableStateOf("") }
    var verdict by remember { mutableStateOf<Boolean?>(null) }  // shown for a moment after each answer
    val focus = remember { FocusRequester() }
    BackHandler { }  // no way out but the answers

    /** A right answer counts as soon as it's typed; Done on a wrong one shows the solution, then a new problem. */
    fun type(s: String) {
        if (verdict != null) return
        input = s.filter { it.isDigit() || it == '-' }.take(5)
        if (solved < count && input.toIntOrNull() == problem.answer) verdict = true
    }

    fun done() {
        if (verdict != null || input.isEmpty() || solved >= count) return  // an empty Done (double Enter) is ignored
        verdict = input.toIntOrNull() == problem.answer
    }

    LaunchedEffect(verdict) {
        val v = verdict ?: return@LaunchedEffect
        delay(if (v) 900 else 2500)
        if (v) solved++
        input = ""
        verdict = null
        if (solved >= count) onSolved() else problem = Problems.next()
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("${solved + 1}/$count", fontSize = 15.sp, color = p.sub)
        Spacer(Modifier.height(28.dp))
        Text(problem.f, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, color = p.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(problem.at + " = ?", fontSize = 22.sp, color = p.accent)
        Spacer(Modifier.height(36.dp))
        val v = verdict
        val border = when (v) { true -> p.accent; false -> p.text; null -> p.text }
        OutlinedTextField(
            input, ::type,
            Modifier.fillMaxWidth().focusRequester(focus)
                .then(if (Store.demo) Modifier.semantics { contentDescription = "answer ${problem.answer}" } else Modifier),
            singleLine = true,
            textStyle = TextStyle(fontSize = 28.sp, textAlign = TextAlign.Center, color = p.text),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { done() }, onGo = { done() }, onNext = { done() }, onSend = { done() }),
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                focusedBorderColor = border, unfocusedBorderColor = if (v == true) p.accent else p.line, cursorColor = p.accent,
            ),
        )
        Spacer(Modifier.height(20.dp))
        Box(Modifier.height(64.dp), contentAlignment = Alignment.TopCenter) {
            when (v) {
                true -> Text(tr("정답", "Correct"), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = p.accent)
                false -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(tr("오답", "Wrong"), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = p.text)
                    Spacer(Modifier.height(6.dp))
                    Text(problem.df + "   " + problem.at + " = " + problem.answer, fontSize = 16.sp, color = p.sub, textAlign = TextAlign.Center)
                }
                null -> Unit
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
