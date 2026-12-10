package com.yardspoul.poultryyards.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.yardspoul.poultryyards.FarmViewModel
import com.yardspoul.poultryyards.Page
import com.yardspoul.poultryyards.ui.dialogs.DialogHost
import com.yardspoul.poultryyards.ui.screens.eggsPage
import com.yardspoul.poultryyards.ui.screens.feedsPage
import com.yardspoul.poultryyards.ui.screens.flocksPage
import com.yardspoul.poultryyards.ui.screens.healthPage
import com.yardspoul.poultryyards.ui.screens.homePage
import com.yardspoul.poultryyards.ui.screens.incubationPage
import com.yardspoul.poultryyards.ui.screens.tasksPage
import com.yardspoul.poultryyards.ui.theme.Palette
import kotlinx.coroutines.delay

/** Breakpoints taken from the web stylesheet's media queries. */
data class Layout(val width: Dp) {
    val narrow = width < 470.dp
    val compact = width < 740.dp
    val statsColumns = if (width < 1020.dp) 2 else 4
    val speciesColumns = if (compact) 3 else 6
    val cardColumns = if (narrow) 1 else if (compact) 2 else 3
    val batchColumns = if (compact) 1 else 2
    val rowInset = if (narrow) 9.dp else 14.dp
    val gridGap = if (narrow) 8.dp else 13.dp
}

val LocalLayout = staticCompositionLocalOf { Layout(360.dp) }

/** Clearance kept under the content for the floating dock. */
val DockClearance = 98.dp

private data class Route(val page: Page, val icon: ArtIcon, val label: String)

private val routes = listOf(
    Route(Page.Home, ArtIcon.Barn, "Home"),
    Route(Page.Flocks, ArtIcon.Birds, "Flocks"),
    Route(Page.Entries, ArtIcon.Egg, "Eggs"),
    Route(Page.Feeds, ArtIcon.Feed, "Feed"),
    Route(Page.Tasks, ArtIcon.Calendar, "Care"),
)

@Composable
fun PoultryYardApp(vm: FarmViewModel) {
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.writeBackup(uri)
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.readBackup(uri)
    }

    BackHandler(enabled = vm.page != Page.Home) {
        vm.go(
            when (vm.page) {
                Page.Incubation -> Page.Entries
                Page.Health -> Page.Tasks
                else -> Page.Home
            }
        )
    }

    // The date can roll over while the app stays open.
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            vm.refreshToday()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Palette.Paper)) {
        val layout = Layout(maxWidth)
        CompositionLocalProvider(LocalLayout provides layout) {
            Column(Modifier.fillMaxSize()) {
                Header(onHome = { vm.go(Page.Home) }, onBackup = vm::backup, showLabel = layout.width >= 340.dp)
                PageContent(vm, layout, Modifier.weight(1f))
            }
            Dock(vm.page, onGo = vm::go, modifier = Modifier.align(Alignment.BottomCenter))
            ToastHost(vm)
            DialogHost(
                vm,
                onSaveBackup = { saveBackup.launch(vm.backupFileName()) },
                onOpenBackup = { openBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
            )
        }
    }
}

@Composable
private fun PageContent(vm: FarmViewModel, layout: Layout, modifier: Modifier) {
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val side = (layout.width * 0.04f).coerceIn(16.dp, 48.dp)
    val wideExtra = ((layout.width - 1360.dp) / 2).coerceAtLeast(0.dp)
    key(vm.page) {
        val list = rememberLazyListState()
        LaunchedEffect(vm.scrollToTop) { list.scrollToItem(0) }
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            state = list,
            contentPadding = PaddingValues(
                start = side + wideExtra, end = side + wideExtra,
                top = if (layout.compact) 15.dp else 30.dp,
                bottom = DockClearance + bottomInset + 14.dp,
            ),
        ) {
            if (vm.loadError.isNotEmpty()) {
                item { Notice(vm.loadError, Modifier.padding(bottom = 17.dp)) }
            }
            when (vm.page) {
                Page.Home -> homePage(vm, layout)
                Page.Flocks -> flocksPage(vm, layout)
                Page.Entries -> eggsPage(vm, layout)
                Page.Incubation -> incubationPage(vm, layout)
                Page.Feeds -> feedsPage(vm, layout)
                Page.Tasks -> tasksPage(vm, layout)
                Page.Health -> healthPage(vm, layout)
            }
        }
    }
}

@Composable
private fun Header(onHome: () -> Unit, onBackup: () -> Unit, showLabel: Boolean) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.linearGradient(listOf(Palette.Dark, Palette.Dark2)))
            .statusBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().height(62.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onHome)
                    .defaultMinSize(minHeight = 44.dp)
                    .padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier
                        .size(43.dp)
                        .drawBehind {
                            drawRoundRect(
                                Color(0xFF935728), topLeft = Offset(0f, 3.dp.toPx()), size = size,
                                cornerRadius = CornerRadius(13.dp.toPx()),
                            )
                        }
                        .clip(RoundedCornerShape(13.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFFFE6A0), Color(0xFFECC781)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(painterResource(ArtIcon.Barn.res), null, Modifier.size(36.dp))
                }
                Text(
                    "Poultry Yard", color = Color(0xFFFFEDCF), fontSize = 17.6.sp,
                    fontWeight = FontWeight(840), letterSpacing = (-0.026).em, maxLines = 1,
                )
            }
            Row(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFF8D6548), RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onBackup)
                    .semantics { contentDescription = "Backup" }
                    .defaultMinSize(minHeight = 44.dp, minWidth = 44.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Image(painterResource(ArtIcon.Backup.res), null, Modifier.size(25.dp))
                if (showLabel) {
                    Text("Backup", color = Color(0xFFFFEDCF), fontSize = 12.8.sp, fontWeight = FontWeight(720))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF78502B)))
    }
}

@Composable
private fun Dock(page: Page, onGo: (Page) -> Unit, modifier: Modifier = Modifier) {
    val active = when (page) {
        Page.Health -> Page.Tasks
        Page.Incubation -> Page.Entries
        else -> page
    }
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
            .widthIn(max = 490.dp)
            .fillMaxWidth()
            .shadow(14.dp, shape, ambientColor = Color(0xFF2B180C), spotColor = Color(0xFF2B180C))
            .clip(shape)
            .background(Brush.linearGradient(0f to Color(0xFF573825), 0.8f to Color(0xFF2E1C13)))
            .border(1.dp, Color(0xFF986040), shape)
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (route in routes) {
            val current = route.page == active
            val itemShape = RoundedCornerShape(14.dp)
            Column(
                Modifier
                    .weight(1f)
                    .clip(itemShape)
                    .then(
                        if (current) {
                            Modifier
                                .background(Brush.verticalGradient(listOf(Color(0xFF986029), Color(0xFF6C4123))))
                                .border(1.dp, Color(0xFFB98347), itemShape)
                        } else Modifier
                    )
                    .clickable(role = Role.Tab) { onGo(route.page) }
                    .semantics { selected = current }
                    .defaultMinSize(minHeight = 64.dp)
                    .padding(top = 4.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            ) {
                Image(painterResource(route.icon.res), null, Modifier.size(38.dp))
                Text(
                    route.label, fontSize = 11.5.sp, fontWeight = FontWeight(760), lineHeight = 12.sp,
                    color = if (current) Color(0xFFFFF4D7) else Color(0xFFFFF0D4), maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun BoxScope.ToastHost(vm: FarmViewModel) {
    val toast = vm.toast
    var lastText by remember { mutableStateOf("") }
    LaunchedEffect(toast) {
        if (toast != null) {
            lastText = toast.text
            delay(4200)
            vm.dismissToast(toast.stamp)
        }
    }
    AnimatedVisibility(
        visible = toast != null,
        enter = fadeIn() + slideInVertically { it / 3 },
        exit = fadeOut() + slideOutVertically { it / 3 },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, bottom = DockClearance + 6.dp),
    ) {
        Text(
            toast?.text ?: lastText,
            modifier = Modifier
                .shadow(8.dp, RoundedCornerShape(13.dp))
                .clip(RoundedCornerShape(13.dp))
                .background(Color(0xFF39261A))
                .padding(horizontal = 16.dp, vertical = 11.dp),
            color = Color(0xFFFFF4E1),
            fontSize = 14.sp,
        )
    }
}
