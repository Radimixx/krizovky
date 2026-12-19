package cz.radimixx.krizovky

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import cz.radimixx.krizovky.ads.AdKind
import cz.radimixx.krizovky.ads.FakeAdManager
import cz.radimixx.krizovky.ui.AppViewModel
import cz.radimixx.krizovky.ui.Screen
import cz.radimixx.krizovky.ui.components.SmallButton
import cz.radimixx.krizovky.ui.screens.DailyScreen
import cz.radimixx.krizovky.ui.screens.GameScreen
import cz.radimixx.krizovky.ui.screens.MenuScreen
import cz.radimixx.krizovky.ui.screens.PuzzleListScreen
import cz.radimixx.krizovky.ui.screens.SettingsScreen
import cz.radimixx.krizovky.ui.screens.ShopScreen
import cz.radimixx.krizovky.ui.screens.SummaryScreen
import cz.radimixx.krizovky.ui.theme.KrizovkyTheme
import cz.radimixx.krizovky.ui.theme.LocalGameColors
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) = vm.onAppPaused()
            override fun onStart(owner: LifecycleOwner) = vm.onAppResumed()
        })
        setContent {
            KrizovkyTheme(skin = vm.profile.activeSkin) {
                App(vm)
            }
        }
    }
}

@Composable
fun App(vm: AppViewModel) {
    val c = LocalGameColors.current
    BackHandler(enabled = vm.screen != Screen.MENU && vm.screen != Screen.LOADING) { vm.goBack() }
    Box(Modifier.fillMaxSize().background(c.background).safeDrawingPadding()) {
        when (vm.screen) {
            Screen.LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            Screen.MENU -> MenuScreen(vm)
            Screen.PUZZLES -> PuzzleListScreen(vm)
            Screen.GAME -> GameScreen(vm)
            Screen.SUMMARY -> SummaryScreen(vm)
            Screen.SHOP -> ShopScreen(vm)
            Screen.DAILY -> DailyScreen(vm)
            Screen.SETTINGS -> SettingsScreen(vm)
        }
        MessageToast(vm, Modifier.align(Alignment.TopCenter))
        AdOverlay(vm.ads)
    }
}

@Composable
private fun MessageToast(vm: AppViewModel, modifier: Modifier) {
    val msg = vm.message
    LaunchedEffect(msg) {
        if (msg != null) {
            delay(2600)
            vm.clearMessage()
        }
    }
    AnimatedVisibility(visible = msg != null, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Box(
            Modifier
                .padding(top = 60.dp, start = 24.dp, end = 24.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xE6222222))
                .clickable { vm.clearMessage() }
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(msg ?: "", color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}

/** Testovací „reklama“ – v ostré verzi ji nahradí AdMob. */
@Composable
private fun AdOverlay(ads: FakeAdManager) {
    val req = ads.current ?: return
    var left by remember(req) { mutableIntStateOf(if (req.kind == AdKind.REWARDED) 3 else 2) }
    LaunchedEffect(req) {
        while (left > 0) {
            delay(1000)
            left--
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xF0101010))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("REKLAMA (test)", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
            Text(
                if (req.kind == AdKind.REWARDED) "Po zhlédnutí získáš odměnu." else "Krátká přestávka mezi křížovkami.",
                color = Color(0xFFCCCCCC), textAlign = TextAlign.Center,
            )
            if (left > 0) {
                Text("$left", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold)
            } else {
                SmallButton(if (req.kind == AdKind.REWARDED) "Získat odměnu" else "Zavřít") { ads.finish(completed = true) }
            }
            if (req.kind == AdKind.REWARDED && left > 0) {
                Text(
                    "Zavřít bez odměny",
                    color = Color(0xFF999999),
                    modifier = Modifier.clickable { ads.finish(completed = false) }.padding(8.dp),
                )
            }
        }
    }
}
