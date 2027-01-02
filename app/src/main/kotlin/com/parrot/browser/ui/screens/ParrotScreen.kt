package com.parrot.browser.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.view.View
import android.webkit.WebChromeClient
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import java.io.File
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.scale
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.shape.CircleShape
import androidx.core.content.ContextCompat
import com.parrot.browser.SariAiEngine
import com.parrot.browser.SariGeneratedFile
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parrot.browser.BrowserOverlay
import com.parrot.browser.BrowserTab
import com.parrot.browser.BrowserUiState
import com.parrot.browser.BrowserViewModel
import com.parrot.browser.DownloadCategory
import com.parrot.browser.DownloadEntry
import com.parrot.browser.DownloadStatus
import com.parrot.browser.ExtensionPopupWebView
import com.parrot.browser.ParrotRemoteClient
import com.parrot.browser.ParrotWebViewHost
import com.parrot.browser.R
import com.parrot.browser.SavedCredential
import com.parrot.browser.SearchEngine
import com.parrot.browser.ThemeMode
import com.parrot.browser.UserAgentProfile
import com.parrot.browser.UserProfile
import com.parrot.browser.ui.icons.VectorIcons
import com.parrot.browser.ui.theme.LocalParrotColors

import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParrotBrowserScreen(
    state: BrowserUiState,
    viewModel: BrowserViewModel,
    onPickExtensionFile: () -> Unit,
    onPickUnpackedFolder: () -> Unit,
    onRequestPip: () -> Unit,
    onEnterFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit
) {
    val colors = LocalParrotColors.current
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val activeTab = state.activeTab
    val displayUrl = remember(activeTab.url) {
        when {
            activeTab.url.contains("127.0.0.1:${com.parrot.browser.ParrotMusicServer.PORT}/player?mode=youtube") -> "parrot://youtube"
            activeTab.url.contains("127.0.0.1:${com.parrot.browser.ParrotMusicServer.PORT}/player?mode=ytmusic") -> "parrot://ytmusic"
            activeTab.url.contains("127.0.0.1:${com.parrot.browser.ParrotMusicServer.PORT}/player?mode=spotify") -> "parrot://spotify"
            else -> activeTab.url
        }
    }
    var addressValue by remember(activeTab.id) { mutableStateOf(TextFieldValue(displayUrl)) }
    var omniboxFocused by remember { mutableStateOf(false) }
    var chromeMenuExpanded by remember { mutableStateOf(false) }
    var adDockMenuExpanded by remember { mutableStateOf(false) }
    val defaultBrowserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshDefaultBrowserStatus()
    }

    LaunchedEffect(displayUrl, activeTab.id) {
        if (!omniboxFocused) {
            addressValue = TextFieldValue(displayUrl)
        }
    }

    LaunchedEffect(omniboxFocused) {
        if (omniboxFocused) {
            kotlinx.coroutines.delay(50)
            addressValue = addressValue.copy(
                selection = TextRange(0, addressValue.text.length)
            )
        }
    }

    val isIntegratedPlayer = activeTab.url.contains("127.0.0.1:${com.parrot.browser.ParrotMusicServer.PORT}")
    // Native Android Back button / gesture: step back cleanly instead of closing the app!
    val canHandleBack = state.sariCallActive ||
        state.activeOverlay != BrowserOverlay.NONE ||
        state.readerArticle != null ||
        state.findBarVisible ||
        state.activePopupExt != null ||
        isIntegratedPlayer ||
        activeTab.canGoBack ||
        state.tabs.size > 1
    BackHandler(enabled = canHandleBack) {
        when {
            state.sariCallActive -> viewModel.setSariCallActive(false)
            state.activeOverlay != BrowserOverlay.NONE -> viewModel.setOverlay(BrowserOverlay.NONE)
            state.readerArticle != null -> viewModel.closeReaderMode()
            state.findBarVisible -> viewModel.toggleFindBar()
            state.activePopupExt != null -> viewModel.closeExtensionPopup()
            isIntegratedPlayer -> viewModel.handleIntegratedPlayerBack()
            activeTab.canGoBack -> viewModel.goBack()
            state.tabs.size > 1 -> viewModel.closeTab(activeTab.id)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF171819))
            .let { if (state.isInPipMode) it else it.statusBarsPadding().navigationBarsPadding().imePadding() }
            .background(colors.bg)
    ) {
        if (!state.isInPipMode && !state.isFullscreenMode) {
        // Chrome-style Top Toolbar (Home + Pill Omnibox + Tab Counter + 3-Dots Menu)
        val topBarBg = if (state.themeFrameColorHex != 0L) Color(state.themeFrameColorHex) else colors.surface
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(topBarBg)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Home Button
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        viewModel.setOverlay(BrowserOverlay.NONE)
                        viewModel.navigateActiveTab("parrot://newtab")
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = VectorIcons.HomeHouse,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Chrome Pill Omnibox (completely borderless)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(colors.surfaceMuted)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (activeTab.url.startsWith("https://")) {
                        VectorIcons.LockShield
                    } else {
                        VectorIcons.SearchLens
                    },
                    contentDescription = "Información del sitio",
                    tint = if (activeTab.url.startsWith("https://")) colors.primary else colors.textSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { viewModel.setSiteInfoSheetVisible(true) }
                )
                Spacer(modifier = Modifier.width(8.dp))
                BasicTextField(
                    value = addressValue,
                    onValueChange = { addressValue = it },
                    singleLine = true,
                    textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.sp),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            focusManager.clearFocus()
                            omniboxFocused = false
                            viewModel.navigateActiveTab(addressValue.text)
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { fs ->
                            val wasFocused = omniboxFocused
                            omniboxFocused = fs.isFocused
                            if (fs.isFocused && !wasFocused) {
                                addressValue = addressValue.copy(
                                    selection = TextRange(0, addressValue.text.length)
                                )
                            }
                        }
                )
                if (omniboxFocused && addressValue.text.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = VectorIcons.CloseIcon,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { addressValue = TextFieldValue("") }
                    )
                }
            }

            if (state.showDefaultExtIcon) {
                Box {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (adDockMenuExpanded) colors.primarySoft else colors.surfaceMuted
                            )
                            .clickable {
                                adDockMenuExpanded = !adDockMenuExpanded
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_launcher_parrot),
                            contentDescription = "Escudo Nativo Parrot",
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                    }
                    DropdownMenu(
                        expanded = adDockMenuExpanded,
                        onDismissRequest = { adDockMenuExpanded = false },
                        offset = DpOffset((-10).dp, 8.dp),
                        shape = RoundedCornerShape(20.dp),
                        containerColor = colors.surface,
                        modifier = Modifier
                            .widthIn(min = 264.dp, max = 286.dp)
                            .heightIn(max = 460.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_launcher_parrot),
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Escudo Nativo Parrot", color = colors.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                                    Text("${state.abBlockedCount} bloqueados · Modo ${state.abMode}/5", color = colors.textSecondary, fontSize = 11.sp)
                                }
                                Switch(
                                    checked = state.adblockEnabled,
                                    onCheckedChange = viewModel::setAdblockEnabled,
                                    colors = SwitchDefaults.colors(checkedTrackColor = colors.primary)
                                )
                            }
                            Text(
                                "Elige 1 modo activo (si falla, cambia a un respaldo):",
                                color = colors.textSecondary,
                                fontSize = 10.5.sp
                            )
                            val abModes = listOf(
                                Triple(1, "1. Escudo Híbrido", "Red + salto x16 en YouTube"),
                                Triple(2, "2. Interceptor Innertube", "Limpia anuncios del JSON"),
                                Triple(3, "3. Cirujano DOM", "Oculta anuncios y avisos"),
                                Triple(4, "4. Reproductor Fantasma", "Salto silencioso directo"),
                                Triple(5, "5. Fortaleza Total", "Todos + bloqueador popups")
                            )
                            abModes.forEach { (id, title, sub) ->
                                val isCur = state.abMode == id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isCur) colors.primarySoft else colors.surfaceMuted)
                                        .clickable {
                                            viewModel.setAbMode(id)
                                            adDockMenuExpanded = false
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            title,
                                            color = if (isCur) colors.primary else colors.textPrimary,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            sub,
                                            color = colors.textSecondary,
                                            fontSize = 10.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isCur) colors.primary else colors.surface)
                                            .padding(horizontal = 7.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            if (isCur) "Activo" else "Respaldo",
                                            color = if (isCur) Color.White else colors.textSecondary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                FlatButton(
                                    modifier = Modifier.weight(1f),
                                    text = "Pausar sitio",
                                    icon = VectorIcons.LockShield,
                                    bg = colors.surfaceMuted,
                                    fg = colors.textPrimary,
                                    onClick = {
                                        adDockMenuExpanded = false
                                        viewModel.toggleAbWhitelistForActiveTab()
                                    }
                                )
                                FlatButton(
                                    text = "Recargar",
                                    icon = VectorIcons.ReloadIcon,
                                    bg = colors.primarySoft,
                                    fg = colors.primary,
                                    onClick = {
                                        adDockMenuExpanded = false
                                        viewModel.reload()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Chrome-style Tab Switcher Box
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (state.activeOverlay == BrowserOverlay.TABS) colors.primarySoft else colors.surfaceMuted
                    )
                    .clickable {
                        val next = if (state.activeOverlay == BrowserOverlay.TABS) {
                            BrowserOverlay.NONE
                        } else {
                            BrowserOverlay.TABS
                        }
                        viewModel.setOverlay(next)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = state.tabs.size.toString(),
                    color = if (state.activeOverlay == BrowserOverlay.TABS) colors.primary else colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Sari AI Toolbar Button (opens dedicated parrot://sari tab!)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (activeTab.url == "parrot://sari") Color(0x337C3AED) else Color.Transparent
                    )
                    .clickable { viewModel.openSariTab() },
                contentAlignment = Alignment.Center
            ) {
                SariLogoBadge(sizeDp = 28)
            }

            // Chrome Three-Dots Overflow Menu
            Box {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(17.dp))
                        .clickable { chromeMenuExpanded = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = VectorIcons.MoreDots,
                        contentDescription = null,
                        tint = colors.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                ChromeOverflowMenu(
                    expanded = chromeMenuExpanded,
                    onDismiss = { chromeMenuExpanded = false },
                    state = state,
                    viewModel = viewModel,
                    onRequestPip = onRequestPip,
                    onSharePage = { viewModel.shareCurrentPage(context) }
                )
            }
        }

        // Solid flat loading bar (animated smoothly)
        val animatedProgress by animateFloatAsState(
            targetValue = (activeTab.progress / 100f).coerceIn(0.05f, 1f),
            animationSpec = tween(180),
            label = "loadProgress"
        )
        AnimatedVisibility(
            visible = activeTab.isLoading && activeTab.progress < 100,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(200))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(colors.surfaceMuted)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = animatedProgress)
                        .height(2.5.dp)
                        .background(colors.primary)
                )
            }
        }

        // Omnibox live suggestions (2-3 Google search suggestions + bookmarks/history URLs with real website favicons)
        val q = addressValue.text.trim().lowercase()
        LaunchedEffect(omniboxFocused, q) {
            if (omniboxFocused && q.isNotEmpty() && addressValue.text != activeTab.url) {
                viewModel.fetchOmniboxSuggestions(addressValue.text.trim())
            } else {
                viewModel.fetchOmniboxSuggestions("")
            }
        }
        val urlSuggestions = if (omniboxFocused && q.isNotEmpty() && addressValue.text != activeTab.url) {
            (state.bookmarks.map { it.title to it.url } +
                state.history.map { it.title to it.url })
                .distinctBy { it.second }
                .filter { it.first.lowercase().contains(q) || it.second.lowercase().contains(q) }
                .take(4)
        } else {
            emptyList()
        }
        LaunchedEffect(urlSuggestions) {
            val hosts = urlSuggestions.mapNotNull { (_, u) ->
                runCatching { android.net.Uri.parse(u).host?.removePrefix("www.") }.getOrNull()?.takeIf { it.isNotBlank() }
            }.distinct()
            if (hosts.isNotEmpty()) viewModel.ensureFaviconsForDomains(hosts)
        }
        val searchSuggestions = if (omniboxFocused && q.isNotEmpty() && addressValue.text != activeTab.url) {
            state.omniboxSearchSuggestions.take(3)
        } else {
            emptyList()
        }
        AnimatedVisibility(
            visible = searchSuggestions.isNotEmpty() || urlSuggestions.isNotEmpty(),
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically(tween(160)) + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                searchSuggestions.forEach { term ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceMuted)
                            .clickable {
                                focusManager.clearFocus()
                                omniboxFocused = false
                                viewModel.navigateActiveTab(term)
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = VectorIcons.SearchLens,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            term,
                            color = colors.textPrimary,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text("Buscar", color = colors.textSecondary, fontSize = 10.sp)
                    }
                }
                urlSuggestions.forEach { (title, url) ->
                    val host = remember(url) {
                        runCatching { android.net.Uri.parse(url).host?.removePrefix("www.") }.getOrNull().orEmpty()
                    }
                    val favBmp = state.homeFavicons[host]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceMuted)
                            .clickable {
                                focusManager.clearFocus()
                                omniboxFocused = false
                                viewModel.navigateActiveTab(url)
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (favBmp != null) {
                            Image(
                                bitmap = favBmp,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        } else {
                            Icon(
                                imageVector = VectorIcons.SearchLens,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title.ifBlank { host.ifBlank { url } }, color = colors.textPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(url, color = colors.textSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Find in Page bar with Motion expand
        AnimatedVisibility(
            visible = state.findBarVisible,
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically(tween(160)) + fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceMuted)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    if (state.findQuery.isEmpty()) {
                        Text("Buscar en la página...", color = colors.textSecondary, fontSize = 12.sp)
                    }
                    BasicTextField(
                        value = state.findQuery,
                        onValueChange = viewModel::updateFindQuery,
                        singleLine = true,
                        textStyle = TextStyle(color = colors.textPrimary, fontSize = 12.sp),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text(
                    text = "${state.findCurrentMatch}/${state.findTotalMatches}",
                    color = colors.textSecondary,
                    fontSize = 11.sp
                )
                SmallSquareIcon(VectorIcons.ChevronUp, colors.surfaceMuted, colors.textPrimary) {
                    viewModel.findNext(false)
                }
                SmallSquareIcon(VectorIcons.ChevronDown, colors.surfaceMuted, colors.textPrimary) {
                    viewModel.findNext(true)
                }
                SmallSquareIcon(VectorIcons.CloseIcon, colors.dangerSoft, colors.danger) {
                    viewModel.toggleFindBar()
                }
            }
        }
        } // end !isInPipMode top bars

        // Status message banner with Motion
        AnimatedVisibility(
            visible = state.statusMessage != null,
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically(tween(180)) + fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.primarySoft)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = state.statusMessage.orEmpty(),
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = VectorIcons.CloseIcon,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable { viewModel.dismissStatusMessage() }
                )
            }
        }

        // Rewards Automation Live Progress Banner
        AnimatedVisibility(
            visible = state.rewardsRunningProgress != null,
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically(tween(180)) + fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.warningSoft)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = state.rewardsRunningProgress.orEmpty(),
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                FlatButton(
                    text = "Detener",
                    icon = VectorIcons.CloseIcon,
                    bg = colors.dangerSoft,
                    fg = colors.danger,
                    onClick = { viewModel.stopRewardsAutoSearch() }
                )
            }
        }

        // GitHub Releases Auto-Update Banner
        val pendingUpdate = state.availableUpdate
        AnimatedVisibility(
            visible = pendingUpdate != null && !state.updateDismissed,
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically(tween(180)) + fadeOut()
        ) {
            if (pendingUpdate != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.secondarySoft)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Nueva versión disponible: v${pendingUpdate.version}",
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        val pct = state.updateDownloadProgress
                        Text(
                            text = if (pct != null) "Descargando actualización ($pct%)..." else "Actualización lista para descargar e instalar.",
                            color = colors.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FlatButton(
                        text = if (state.updateDownloadProgress != null) "${state.updateDownloadProgress}%" else "Instalar",
                        icon = VectorIcons.DownloadArrow,
                        bg = colors.primary,
                        fg = colors.onPrimary,
                        onClick = { viewModel.downloadAndInstallUpdate() }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    SmallSquareIcon(VectorIcons.CloseIcon, colors.surfaceMuted, colors.textSecondary) {
                        viewModel.dismissUpdateBanner()
                    }
                }
            }

            if (omniboxFocused && addressValue.text.trim().isNotEmpty() && state.activeOverlay == BrowserOverlay.NONE) {
                val q = addressValue.text.trim().lowercase()
                val matchingTabs = state.tabs.filter {
                    it.id != state.activeTabId && (it.title.lowercase().contains(q) || it.url.lowercase().contains(q))
                }.take(2)
                val matchingLinks = (state.bookmarks.map { it.title to it.url } + state.history.map { it.title to it.url })
                    .distinctBy { it.second }
                    .filter { it.first.lowercase().contains(q) || it.second.lowercase().contains(q) }
                    .take(4)
                if (matchingTabs.isNotEmpty() || matchingLinks.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        matchingTabs.forEach { t ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.primarySoft)
                                    .clickable {
                                        focusManager.clearFocus()
                                        omniboxFocused = false
                                        viewModel.selectTab(t.id)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(VectorIcons.TabsGrid, null, tint = colors.primary, modifier = Modifier.size(15.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(t.title.ifBlank { t.url }, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Cambiar a pestaña abierta", color = colors.primary, fontSize = 11.sp)
                                }
                            }
                        }
                        matchingLinks.forEach { (title, url) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceMuted)
                                    .clickable {
                                        focusManager.clearFocus()
                                        omniboxFocused = false
                                        viewModel.navigateActiveTab(url)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(VectorIcons.SearchLens, null, tint = colors.textSecondary, modifier = Modifier.size(15.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(title.ifBlank { url }, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(url, color = colors.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            val extPrompt = state.externalAppPrompt
            if (extPrompt != null && state.activeOverlay == BrowserOverlay.NONE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.primarySoft)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(VectorIcons.ShareIcon, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "¿Abrir en ${extPrompt.appName}?",
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Tienes esta app instalada en tu dispositivo",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                    FlatButton(
                        text = "Abrir",
                        icon = VectorIcons.CheckMark,
                        bg = colors.primary,
                        fg = colors.onPrimary,
                        onClick = { viewModel.confirmOpenExternalApp() }
                    )
                    SmallSquareIcon(VectorIcons.CloseIcon, colors.surface, colors.textSecondary) {
                        viewModel.dismissExternalAppPrompt()
                    }
                }
            }

            if (!state.isDefaultBrowser && !state.defaultBrowserPromptDismissed && state.availableUpdate == null && state.activeOverlay == BrowserOverlay.NONE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.primarySoft)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hacer de Parrot tu navegador predeterminado",
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Abre tus enlaces web directamente en Parrot.",
                            color = colors.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FlatButton(
                        text = "Elegir",
                        icon = VectorIcons.CheckMark,
                        bg = colors.primary,
                        fg = colors.onPrimary,
                        onClick = {
                            defaultBrowserLauncher.launch(viewModel.createDefaultBrowserIntent())
                        }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    SmallSquareIcon(VectorIcons.CloseIcon, colors.surfaceMuted, colors.textSecondary) {
                        viewModel.dismissDefaultBrowserPrompt()
                    }
                }
            }
        }

        // Main Content Area (WebView + 2-Swipe Pull-to-Refresh + Overlay)
        val pullRefreshState = rememberPullToRefreshState()
        val scope = rememberCoroutineScope()
        var isPullRefreshing by remember { mutableStateOf(false) }
        var pullArmedAtMs by remember { mutableLongStateOf(0L) }

        LaunchedEffect(activeTab.isLoading) {
            if (!activeTab.isLoading && isPullRefreshing) {
                isPullRefreshing = false
                pullArmedAtMs = 0L
                pullRefreshState.animateToHidden()
            }
        }

        LaunchedEffect(activeTab.isAtTop) {
            if (!activeTab.isAtTop) {
                pullArmedAtMs = 0L
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .pointerInput(activeTab.id, activeTab.isAtTop, state.isInPipMode, state.activeOverlay, isIntegratedPlayer) {
                    if (state.isInPipMode || state.activeOverlay != BrowserOverlay.NONE || isIntegratedPlayer) return@pointerInput
                    awaitPointerEventScope {
                        var startY = 0f
                        var tracking = false
                        var triggeredPull = false
                        var firstArmPull = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull() ?: continue
                            if (change.pressed && !tracking) {
                                startY = change.position.y
                                tracking = true
                                triggeredPull = false
                                firstArmPull = false
                            } else if (change.pressed && tracking) {
                                val dy = change.position.y - startY
                                val isArmed = System.currentTimeMillis() - pullArmedAtMs <= 3000L
                                if (activeTab.isAtTop && dy > 24f && !isPullRefreshing) {
                                    if (isArmed) {
                                        triggeredPull = true
                                        val fraction = ((dy - 24f) / 260f).coerceIn(0f, 1.35f)
                                        scope.launch { pullRefreshState.snapTo(fraction) }
                                    } else if (dy > 90f) {
                                        firstArmPull = true
                                    }
                                } else if (triggeredPull && dy <= 0f) {
                                    triggeredPull = false
                                    scope.launch { pullRefreshState.animateToHidden() }
                                }
                            } else if (!change.pressed && tracking) {
                                tracking = false
                                if (triggeredPull) {
                                    if (pullRefreshState.distanceFraction >= 1f) {
                                        isPullRefreshing = true
                                        pullArmedAtMs = 0L
                                        scope.launch { pullRefreshState.animateToThreshold() }
                                        viewModel.reload()
                                    } else {
                                        scope.launch { pullRefreshState.animateToHidden() }
                                    }
                                    triggeredPull = false
                                } else if (firstArmPull) {
                                    pullArmedAtMs = System.currentTimeMillis()
                                    firstArmPull = false
                                }
                            }
                        }
                    }
                }
        ) {
            if (activeTab.url == "parrot://newtab") {
                ParrotAndroidHomeScreen(state = state, viewModel = viewModel)
            } else if (activeTab.url == "parrot://sari") {
                SariAiOverlay(
                    state = state,
                    viewModel = viewModel,
                    onBack = { viewModel.closeTab(activeTab.id) }
                )
            } else if (activeTab.url == "parrot://downloads") {
                DownloadsOverlay(
                    state = state,
                    isStandaloneTab = true,
                    onBack = { viewModel.closeTab(activeTab.id) },
                    onOpenFile = viewModel::openDownloadedFile,
                    onShareFile = viewModel::shareDownloadedFile,
                    onCancelDownload = viewModel::cancelDownload,
                    onClearDownloads = viewModel::clearDownloads,
                    onRemoveDownload = viewModel::removeDownload,
                    onOpenFolder = viewModel::openDownloadsFolder,
                    onOpenDownloadsTab = viewModel::openDownloadsTab,
                    onOpenSettings = { viewModel.setOverlay(BrowserOverlay.SETTINGS) }
                )
            } else {
                key(activeTab.id) {
                    ParrotWebViewHost(
                        modifier = Modifier.fillMaxSize(),
                        tab = activeTab,
                        state = state,
                        viewModel = viewModel,
                        onEnterFullscreen = onEnterFullscreen,
                        onExitFullscreen = onExitFullscreen
                    )
                }
            }

            if (!state.isInPipMode && state.activeOverlay == BrowserOverlay.NONE && !isIntegratedPlayer) {
                PullToRefreshDefaults.Indicator(
                    state = pullRefreshState,
                    isRefreshing = isPullRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                    containerColor = colors.surface,
                    color = colors.primary
                )
            }

            AnimatedContent(
                targetState = state.activeOverlay,
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInVertically(spring(stiffness = Spring.StiffnessMediumLow)) { it / 14 })
                        .togetherWith(fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 18 })
                },
                label = "overlayMotion"
            ) { overlay ->
            when (overlay) {
                BrowserOverlay.NONE -> {}
                BrowserOverlay.TABS -> TabsOverlay(
                    state = state,
                    onSelectTab = viewModel::selectTab,
                    onCloseTab = viewModel::closeTab,
                    onTogglePin = viewModel::togglePinTab,
                    onDuplicateTab = viewModel::duplicateTab,
                    onToggleMute = viewModel::toggleMuteTab,
                    onCloseOtherTabs = { viewModel.closeOtherTabs(state.activeTabId) },
                    onNewTab = { viewModel.newTab() },
                    onNewIncognito = { viewModel.newTab(isIncognito = true) },
                    onReopenClosed = viewModel::reopenLastClosedTab,
                    onOpenQr = { url -> viewModel.openQrForUrl(url) },
                    onSaveToReadingList = { title, url -> viewModel.addUrlToReadingList(title, url) },
                    onDone = { viewModel.setOverlay(BrowserOverlay.NONE) }
                )
                BrowserOverlay.EXTENSIONS -> ExtensionsOverlay(
                    state = state,
                    onBack = { viewModel.setOverlay(BrowserOverlay.NONE) },
                    onPickFile = onPickExtensionFile,
                    onPickFolder = onPickUnpackedFolder,
                    onToggleDevMode = viewModel::setDeveloperMode,
                    onOpenPopup = viewModel::openExtensionPopup,
                    onReloadExt = viewModel::reloadExtension,
                    onOpenChromeStore = {
                        viewModel.navigateActiveTab("https://chromewebstore.google.com")
                    },
                    onOpenEdgeStore = {
                        viewModel.navigateActiveTab("https://microsoftedge.microsoft.com/addons/Microsoft-Edge-Extensions-Home")
                    },
                    onToggleExt = viewModel::toggleExtension,
                    onRemoveExt = viewModel::removeExtension
                )
                BrowserOverlay.LIBRARY -> LibraryOverlay(
                    state = state,
                    onBack = { viewModel.setOverlay(BrowserOverlay.NONE) },
                    onOpenUrl = viewModel::navigateActiveTab,
                    onBookmarkCurrent = viewModel::toggleBookmarkCurrent,
                    onClearHistory = viewModel::clearHistory
                )
                BrowserOverlay.COLLECTIONS -> CollectionsAndReadingOverlay(
                    state = state,
                    viewModel = viewModel,
                    onBack = { viewModel.setOverlay(BrowserOverlay.NONE) }
                )
                BrowserOverlay.REMOTE -> RemoteControlOverlay(
                    state = state,
                    viewModel = viewModel,
                    onBack = { viewModel.setOverlay(BrowserOverlay.NONE) }
                )
                BrowserOverlay.PASSWORDS -> PasswordsOverlay(
                    state = state,
                    viewModel = viewModel,
                    onBack = { viewModel.setOverlay(BrowserOverlay.NONE) }
                )
                BrowserOverlay.DOWNLOADS -> DownloadsOverlay(
                    state = state,
                    isStandaloneTab = false,
                    onBack = { viewModel.setOverlay(BrowserOverlay.NONE) },
                    onOpenFile = viewModel::openDownloadedFile,
                    onShareFile = viewModel::shareDownloadedFile,
                    onCancelDownload = viewModel::cancelDownload,
                    onClearDownloads = viewModel::clearDownloads,
                    onRemoveDownload = viewModel::removeDownload,
                    onOpenFolder = viewModel::openDownloadsFolder,
                    onOpenDownloadsTab = viewModel::openDownloadsTab,
                    onOpenSettings = { viewModel.setOverlay(BrowserOverlay.SETTINGS) }
                )
                BrowserOverlay.SARI -> SariAiOverlay(
                    state = state,
                    viewModel = viewModel,
                    onBack = { viewModel.setOverlay(BrowserOverlay.NONE) }
                )
                BrowserOverlay.SETTINGS -> SettingsOverlay(
                    state = state,
                    viewModel = viewModel,
                    onRequestDefaultBrowser = {
                        defaultBrowserLauncher.launch(viewModel.createDefaultBrowserIntent())
                    },
                    onBack = { viewModel.setOverlay(BrowserOverlay.NONE) },
                    onSharePage = { viewModel.shareCurrentPage(context) },
                    onRequestPip = onRequestPip
                )
            }
            }

            // Floating Green YouTube Download + Mini-Window + Headphones
            val showMediaControls = !state.isInPipMode &&
                state.activeOverlay == BrowserOverlay.NONE &&
                state.readerArticle == null &&
                state.activePopupExt == null &&
                viewModel.isMediaSiteUrl(activeTab.url)
            val showGreenYouTubeDownload = !state.isInPipMode &&
                state.activeOverlay == BrowserOverlay.NONE &&
                state.readerArticle == null &&
                state.activePopupExt == null &&
                viewModel.isYouTubeWatchUrl(activeTab.url)

            val pulseTransition = rememberInfiniteTransition(label = "ytDownloadPulse")
            val pulseScale by pulseTransition.animateFloat(
                initialValue = 0.88f,
                targetValue = 1.24f,
                animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
                label = "ytDownloadDotScale"
            )

            val headphonesBg by animateColorAsState(
                targetValue = if (state.backgroundPlaybackEnabled) colors.primary else colors.surface.copy(alpha = 0.94f),
                animationSpec = tween(220),
                label = "headphonesBg"
            )
            val headphonesFg by animateColorAsState(
                targetValue = if (state.backgroundPlaybackEnabled) colors.onPrimary else colors.textPrimary,
                animationSpec = tween(220),
                label = "headphonesFg"
            )

            // Floating Exit Fullscreen Pill (when in mobile fullscreen mode)
            if (state.isFullscreenMode && !state.isInPipMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp, end = 12.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xCC14171C))
                        .clickable { viewModel.setFullscreenMode(false) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text("Salir pantalla completa", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Individually Draggable & Pinnable (long-press -> Fijar / Desfijar) Mini-Window (PiP) + Headphones
            var pipOffX by remember { mutableFloatStateOf(0f) }
            var pipOffY by remember { mutableFloatStateOf(-64f) }
            var pipPinned by remember { mutableStateOf(false) }
            var pipMenuOpen by remember { mutableStateOf(false) }

            var hpOffX by remember { mutableFloatStateOf(0f) }
            var hpOffY by remember { mutableFloatStateOf(0f) }
            var hpPinned by remember { mutableStateOf(false) }
            var hpMenuOpen by remember { mutableStateOf(false) }

            if (showMediaControls) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = 18.dp)
                        .offset { androidx.compose.ui.unit.IntOffset(pipOffX.toInt(), pipOffY.toInt()) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surface.copy(alpha = 0.95f))
                            .pointerInput(pipPinned) {
                                detectDragGestures { change, dragAmount ->
                                    if (!pipPinned) {
                                        change.consume()
                                        pipOffX = (pipOffX + dragAmount.x).coerceIn(-800f, 12f)
                                        pipOffY = (pipOffY + dragAmount.y).coerceIn(-1200f, 12f)
                                    }
                                }
                            }
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = { onRequestPip() },
                                    onLongPress = { pipMenuOpen = true }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = VectorIcons.PipWindow,
                            contentDescription = "Mini Ventana",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        if (pipPinned) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFF0284C7))
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = pipMenuOpen,
                        onDismissRequest = { pipMenuOpen = false },
                        containerColor = colors.surface,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (pipPinned) "Fijar ✓" else "Fijar", color = colors.textPrimary, fontSize = 13.sp) },
                            onClick = { pipPinned = true; pipMenuOpen = false }
                        )
                        DropdownMenuItem(
                            text = { Text(if (!pipPinned) "Desfijar ✓" else "Desfijar", color = colors.textPrimary, fontSize = 13.sp) },
                            onClick = { pipPinned = false; pipMenuOpen = false }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = 18.dp)
                        .offset { androidx.compose.ui.unit.IntOffset(hpOffX.toInt(), hpOffY.toInt()) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(headphonesBg)
                            .pointerInput(hpPinned) {
                                detectDragGestures { change, dragAmount ->
                                    if (!hpPinned) {
                                        change.consume()
                                        hpOffX = (hpOffX + dragAmount.x).coerceIn(-800f, 12f)
                                        hpOffY = (hpOffY + dragAmount.y).coerceIn(-1200f, 12f)
                                    }
                                }
                            }
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = { viewModel.activateBackgroundAudioNow() },
                                    onLongPress = { hpMenuOpen = true }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = VectorIcons.Headphones,
                            contentDescription = "Audio en segundo plano",
                            tint = headphonesFg,
                            modifier = Modifier.size(22.dp)
                        )
                        if (hpPinned) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(5.dp)
                                    .size(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFF0284C7))
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = hpMenuOpen,
                        onDismissRequest = { hpMenuOpen = false },
                        containerColor = colors.surface,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (hpPinned) "Fijar ✓" else "Fijar", color = colors.textPrimary, fontSize = 13.sp) },
                            onClick = { hpPinned = true; hpMenuOpen = false }
                        )
                        DropdownMenuItem(
                            text = { Text(if (!hpPinned) "Desfijar ✓" else "Desfijar", color = colors.textPrimary, fontSize = 13.sp) },
                            onClick = { hpPinned = false; hpMenuOpen = false }
                        )
                    }
                }
            }

            // Native YouTube Music / Video Download Quality Sheet (with best/worst explanations)
            if (state.ytDownloadSheetVisible) {
                YouTubeDownloadSheet(
                    state = state,
                    onSelectOption = { viewModel.startYouTubeMediaDownload(it) },
                    onDismiss = { viewModel.closeYouTubeDownloadSheet() }
                )
            }

            // Live Download Manager Floating Card (like Edge/Chrome active download popup)
            val popupDl = state.activeDownload
            androidx.compose.animation.AnimatedVisibility(
                visible = state.activeDownloadPopupVisible && popupDl != null,
                enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { -it / 2 },
                exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 12.dp, start = 12.dp)
            ) {
                if (popupDl != null) {
                    val dlVis = downloadFileVisual(popupDl.fileName, popupDl.mimeType, colors.primary)
                    val dlBounce by pulseTransition.animateFloat(
                        initialValue = -2.5f,
                        targetValue = 2.5f,
                        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
                        label = "dlEntryBounce"
                    )
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surface,
                        shadowElevation = 14.dp,
                        modifier = Modifier
                            .widthIn(min = 270.dp, max = 350.dp)
                            .clickable { viewModel.openDownloadsTab() }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(if (popupDl.isCompleted) Color(0xFF288E56).copy(alpha = 0.18f) else colors.primarySoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (popupDl.isCompleted) VectorIcons.CheckMark else VectorIcons.DownloadArrow,
                                            contentDescription = null,
                                            tint = if (popupDl.isCompleted) Color(0xFF288E56) else colors.primary,
                                            modifier = Modifier
                                                .size(13.dp)
                                                .offset(y = if (popupDl.isCompleted) 0.dp else dlBounce.dp)
                                        )
                                    }
                                    Text(
                                        text = when {
                                            popupDl.isCompleted -> "Descarga completada"
                                            popupDl.isPaused -> "En pausa (${popupDl.pct}%)"
                                            else -> "Descargando (${popupDl.pct}%)"
                                        },
                                        color = colors.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                SmallSquareIcon(VectorIcons.CloseIcon, colors.surfaceMuted, colors.textPrimary) {
                                    viewModel.dismissActiveDownloadPopup()
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceMuted)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FileTypeBadgeIcon(
                                    icon = dlVis.icon,
                                    extLabel = dlVis.extBadge,
                                    accent = dlVis.color
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = popupDl.fileName,
                                        color = colors.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = popupDl.detail,
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(colors.surface)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth((popupDl.pct.coerceIn(2, 100) / 100f))
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(if (popupDl.isCompleted) Color(0xFF288E56) else colors.primary)
                                        )
                                    }
                                }
                                if (!popupDl.isCompleted && popupDl.id.isNotBlank()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        SmallSquareIcon(
                                            icon = if (popupDl.isPaused) VectorIcons.PlayTriangle else VectorIcons.PauseBars,
                                            bg = colors.surface,
                                            tint = colors.primary
                                        ) {
                                            viewModel.togglePauseDownload(popupDl.id)
                                        }
                                        SmallSquareIcon(
                                            icon = VectorIcons.CloseIcon,
                                            bg = colors.dangerSoft,
                                            tint = colors.danger
                                        ) {
                                            viewModel.cancelDownload(popupDl.id)
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (popupDl.isCompleted) {
                                    FlatButton(
                                        modifier = Modifier.weight(1f),
                                        text = "Abrir archivo",
                                        icon = VectorIcons.CheckMark,
                                        bg = colors.primary,
                                        fg = colors.onPrimary,
                                        onClick = {
                                            val entry = state.downloads.firstOrNull { it.id == popupDl.id }
                                                ?: DownloadEntry(
                                                    id = popupDl.id,
                                                    fileName = popupDl.fileName,
                                                    url = "",
                                                    timestamp = System.currentTimeMillis(),
                                                    localPath = popupDl.localPath,
                                                    mimeType = popupDl.mimeType
                                                )
                                            viewModel.dismissActiveDownloadPopup()
                                            viewModel.openDownloadedFile(entry)
                                        }
                                    )
                                } else if (popupDl.id.isNotBlank()) {
                                    FlatButton(
                                        modifier = Modifier.weight(1f),
                                        text = "Cancelar",
                                        icon = VectorIcons.CloseIcon,
                                        bg = colors.dangerSoft,
                                        fg = colors.danger,
                                        onClick = { viewModel.cancelDownload(popupDl.id) }
                                    )
                                }
                                FlatButton(
                                    modifier = Modifier.weight(1f),
                                    text = "Ver gestor",
                                    icon = VectorIcons.DownloadArrow,
                                    bg = colors.surfaceMuted,
                                    fg = colors.textPrimary,
                                    onClick = {
                                        viewModel.dismissActiveDownloadPopup()
                                        viewModel.openDownloadsTab()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Reader Mode Overlay
            val article = state.readerArticle
            if (article != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.bg)
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Modo Lectura",
                            color = colors.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        SmallSquareIcon(VectorIcons.CloseIcon, colors.surfaceMuted, colors.textPrimary) {
                            viewModel.closeReaderMode()
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surface)
                            .verticalScroll(rememberScrollState())
                            .padding(18.dp)
                    ) {
                        Text(
                            text = article.title,
                            color = colors.textPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = article.content,
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            lineHeight = 23.sp
                        )
                    }
                }
            }

            // Extension Popup Sheet (e.g. AdDock popup.html)
            val popupExt = state.activePopupExt
            if (popupExt != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.bg)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                            .background(colors.surface)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = popupExt.name,
                            color = colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surfaceMuted)
                                .clickable { viewModel.closeExtensionPopup() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = VectorIcons.CloseIcon,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    ExtensionPopupWebView(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)),
                        ext = popupExt,
                        viewModel = viewModel
                    )
                }
            }

            // Floating Read Aloud active indicator pill
            if (state.isReadingAloud) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 86.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(colors.surface)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(VectorIcons.Headphones, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                    Text("Leyendo en voz alta...", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    FlatButton(
                        text = "Detener",
                        icon = VectorIcons.CloseIcon,
                        bg = colors.dangerSoft,
                        fg = colors.danger,
                        onClick = { viewModel.stopReadAloud() }
                    )
                }
            }

            // Site Info & Cookies Modal Sheet
            if (state.siteInfoSheetVisible) {
                val siteHost = runCatching { android.net.Uri.parse(activeTab.url).host.orEmpty() }.getOrDefault("").ifBlank { activeTab.url }
                val isHttps = activeTab.url.startsWith("https://")
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable { viewModel.setSiteInfoSheetVisible(false) },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                            .background(colors.surface)
                            .clickable(enabled = false) {}
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isHttps) colors.primarySoft else colors.surfaceMuted),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(VectorIcons.LockShield, null, tint = if (isHttps) colors.primary else colors.textSecondary, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(siteHost, color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (isHttps) "Conexión segura (HTTPS)" else "Sitio local o sin cifrar", color = colors.textSecondary, fontSize = 12.sp)
                            }
                            SmallSquareIcon(VectorIcons.CloseIcon, colors.surfaceMuted, colors.textPrimary) {
                                viewModel.setSiteInfoSheetVisible(false)
                            }
                        }
                        ToggleRow(
                            title = "Bloqueador AdDock activo",
                            checked = state.adblockEnabled,
                            onCheckedChange = viewModel::setAdblockEnabled
                        )
                        ToggleRow(
                            title = "Vista de escritorio",
                            checked = activeTab.isDesktop,
                            onCheckedChange = { viewModel.toggleDesktopForActiveTab() }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Limpiar cookies",
                                icon = VectorIcons.TrashBin,
                                bg = colors.dangerSoft,
                                fg = colors.danger,
                                onClick = { viewModel.clearCurrentSiteCookies() }
                            )
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Código QR",
                                icon = VectorIcons.ShareIcon,
                                bg = colors.primarySoft,
                                fg = colors.primary,
                                onClick = { viewModel.openQrForCurrentPage() }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Traducir página",
                                icon = VectorIcons.ReloadIcon,
                                bg = colors.surfaceMuted,
                                fg = colors.textPrimary,
                                onClick = {
                                    viewModel.setSiteInfoSheetVisible(false)
                                    viewModel.translateActivePage()
                                }
                            )
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = if (state.isReadingAloud) "Detener voz" else "Leer en voz alta",
                                icon = VectorIcons.Headphones,
                                bg = if (state.isReadingAloud) colors.primarySoft else colors.surfaceMuted,
                                fg = if (state.isReadingAloud) colors.primary else colors.textPrimary,
                                onClick = {
                                    viewModel.setSiteInfoSheetVisible(false)
                                    viewModel.toggleReadAloud()
                                }
                            )
                        }
                        FlatButton(
                            modifier = Modifier.fillMaxWidth(),
                            text = "Copiar enlace limpio (sin rastreadores)",
                            icon = VectorIcons.BookmarkStar,
                            bg = colors.surfaceMuted,
                            fg = colors.textPrimary,
                            onClick = {
                                val clean = viewModel.cleanTrackingUrl(activeTab.url)
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("url", clean))
                                viewModel.setSiteInfoSheetVisible(false)
                            }
                        )
                    }
                }
            }

            // Chrome/Edge Long-Press Link & Image Context Sheet
            val lpTarget = state.longPressTarget
            if (lpTarget != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable { viewModel.setLongPressTarget(null) },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                            .background(colors.surface)
                            .clickable(enabled = false) {}
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (lpTarget.isImage) "Opciones de imagen" else "Opciones de enlace",
                                color = colors.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            SmallSquareIcon(VectorIcons.CloseIcon, colors.surfaceMuted, colors.textPrimary) {
                                viewModel.setLongPressTarget(null)
                            }
                        }
                        Text(lpTarget.url, color = colors.textSecondary, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Nueva pestaña",
                                icon = VectorIcons.PlusIcon,
                                bg = colors.primarySoft,
                                fg = colors.primary,
                                onClick = {
                                    viewModel.newTab(url = lpTarget.url, isIncognito = false)
                                    viewModel.setLongPressTarget(null)
                                }
                            )
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Incógnito",
                                icon = VectorIcons.LockShield,
                                bg = colors.surfaceMuted,
                                fg = colors.textPrimary,
                                onClick = {
                                    viewModel.newTab(url = lpTarget.url, isIncognito = true)
                                    viewModel.setLongPressTarget(null)
                                }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Copiar limpio",
                                icon = VectorIcons.BookmarkStar,
                                bg = colors.surfaceMuted,
                                fg = colors.textPrimary,
                                onClick = {
                                    val clean = viewModel.cleanTrackingUrl(lpTarget.url)
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("url", clean))
                                    viewModel.setLongPressTarget(null)
                                }
                            )
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = if (lpTarget.isImage) "Descargar img" else "Descargar",
                                icon = VectorIcons.DownloadArrow,
                                bg = colors.primary,
                                fg = colors.onPrimary,
                                onClick = {
                                    viewModel.startManagedDownload(
                                        url = lpTarget.url,
                                        mimeType = if (lpTarget.isImage) "image/jpeg" else ""
                                    )
                                    viewModel.setLongPressTarget(null)
                                }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Generar código QR",
                                icon = VectorIcons.ShareIcon,
                                bg = colors.primarySoft,
                                fg = colors.primary,
                                onClick = {
                                    val targetUrl = lpTarget.url
                                    viewModel.setLongPressTarget(null)
                                    viewModel.openQrForUrl(targetUrl)
                                }
                            )
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Lista de lectura",
                                icon = VectorIcons.BookReader,
                                bg = colors.surfaceMuted,
                                fg = colors.textPrimary,
                                onClick = {
                                    viewModel.addUrlToReadingList(lpTarget.url, lpTarget.url)
                                    viewModel.setLongPressTarget(null)
                                }
                            )
                        }
                    }
                }
            }

            // Remote Control PIN Prompt Modal (multi-user protection)
            val pinDev = state.remotePinPromptDevice
            if (pinDev != null) {
                var pinDraft by remember(pinDev.deviceId) { mutableStateOf("") }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable { viewModel.dismissRemotePinPrompt() },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(colors.surface)
                            .clickable(enabled = false) {}
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Conectar a ${pinDev.deviceName}", color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (pinDev.account.isNotBlank()) "Este PC está vinculado a ${pinDev.account}. Ingresa su PIN de 4 dígitos o usa la misma cuenta." else "Ingresa el PIN de 4 dígitos mostrado en Configuración de este PC.",
                            color = colors.textSecondary,
                            fontSize = 12.5.sp
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceMuted)
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            BasicTextField(
                                value = pinDraft,
                                onValueChange = { if (it.length <= 6) pinDraft = it },
                                singleLine = true,
                                textStyle = TextStyle(color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                cursorBrush = SolidColor(colors.primary),
                                decorationBox = { inner ->
                                    if (pinDraft.isEmpty()) Text("PIN de 4 dígitos", color = colors.textSecondary, fontSize = 14.sp)
                                    inner()
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Cancelar",
                                icon = VectorIcons.CloseIcon,
                                bg = colors.surfaceMuted,
                                fg = colors.textPrimary,
                                onClick = { viewModel.dismissRemotePinPrompt() }
                            )
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Conectar",
                                icon = VectorIcons.CheckMark,
                                bg = colors.primary,
                                fg = colors.onPrimary,
                                onClick = { viewModel.connectRemoteDevice(pinDev, pinDraft) }
                            )
                        }
                    }
                }
            }

            // QR Code Share Modal Dialog
            val qrUrl = state.qrDialogUrl
            if (qrUrl != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable { viewModel.closeQrDialog() },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(colors.surface)
                            .clickable(enabled = false) {}
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Código QR", color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            SmallSquareIcon(VectorIcons.CloseIcon, colors.surfaceMuted, colors.textPrimary) {
                                viewModel.closeQrDialog()
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(224.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = state.qrBitmap
                            if (bmp != null) {
                                Image(bitmap = bmp, contentDescription = "Código QR", modifier = Modifier.size(204.dp))
                            } else {
                                Text("Generando QR...", color = Color(0xFF4A5056), fontSize = 13.sp)
                            }
                        }
                        Text(qrUrl, color = colors.textSecondary, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Copiar",
                                icon = VectorIcons.BookmarkStar,
                                bg = colors.surfaceMuted,
                                fg = colors.textPrimary,
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("url", qrUrl))
                                    viewModel.closeQrDialog()
                                }
                            )
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Compartir",
                                icon = VectorIcons.ShareIcon,
                                bg = colors.primary,
                                fg = colors.onPrimary,
                                onClick = {
                                    viewModel.closeQrDialog()
                                    viewModel.shareCurrentPage(context)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChromeOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    state: BrowserUiState,
    viewModel: BrowserViewModel,
    onRequestPip: () -> Unit,
    onSharePage: () -> Unit
) {
    val colors = LocalParrotColors.current
    val activeTab = state.activeTab

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        modifier = Modifier.width(if (state.homeStyle == "edge") 304.dp else 276.dp)
    ) {
        if (state.homeStyle == "edge") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tiles = listOf(
                    Triple(VectorIcons.PlusIcon, "Nueva") { viewModel.newTab() },
                    Triple(VectorIcons.LockShield, "Privada") { viewModel.newTab(isIncognito = true) },
                    Triple(VectorIcons.BookmarkStar, "Favoritos") { viewModel.setOverlay(BrowserOverlay.LIBRARY) },
                    Triple(VectorIcons.HistoryClock, "Historial") { viewModel.setOverlay(BrowserOverlay.LIBRARY) },
                    Triple(VectorIcons.DownloadArrow, "Descargas") { viewModel.setOverlay(BrowserOverlay.DOWNLOADS) },
                    Triple(VectorIcons.PuzzleExtension, "Extensiones") { viewModel.setOverlay(BrowserOverlay.EXTENSIONS) },
                    Triple(VectorIcons.UserAccount, "Claves") { viewModel.setOverlay(BrowserOverlay.PASSWORDS) },
                    Triple(VectorIcons.PipWindow, "Mini") { onRequestPip() },
                    Triple(VectorIcons.SearchLens, "Buscar") { viewModel.toggleFindBar() },
                    Triple(VectorIcons.DesktopMonitor, "PC") { viewModel.toggleDesktopForActiveTab() },
                    Triple(VectorIcons.PipWindow, "Completa") { viewModel.toggleFullscreenMode() },
                    Triple(VectorIcons.ShareIcon, "Compartir") { onSharePage() },
                    Triple(VectorIcons.SettingsSliders, "Ajustes") { viewModel.setOverlay(BrowserOverlay.SETTINGS) }
                )
                tiles.chunked(4).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowItems.forEach { (ico, lbl, act) ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceMuted)
                                    .clickable { onDismiss(); act() }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = ico,
                                    contentDescription = lbl,
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = lbl,
                                    color = colors.textPrimary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            return@DropdownMenu
        }

        // Chrome's signature top 5-icon action row (spacious phone touch targets)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceMuted)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolbarIconButton(icon = VectorIcons.BackArrow, enabled = activeTab.canGoBack) {
                onDismiss()
                viewModel.goBack()
            }
            ToolbarIconButton(icon = VectorIcons.ForwardArrow, enabled = activeTab.canGoForward) {
                onDismiss()
                viewModel.goForward()
            }
            ToolbarIconButton(
                icon = VectorIcons.BookmarkStar,
                active = state.bookmarks.any { it.url == activeTab.url }
            ) {
                onDismiss()
                viewModel.toggleBookmarkCurrent()
            }
            ToolbarIconButton(icon = VectorIcons.PipWindow) {
                onDismiss()
                onRequestPip()
            }
            ToolbarIconButton(icon = VectorIcons.ReloadIcon) {
                onDismiss()
                viewModel.reload()
            }
        }

        ChromeMenuItem(
            icon = VectorIcons.PlusIcon,
            label = "Nueva pestaña",
            onClick = { onDismiss(); viewModel.newTab() }
        )
        ChromeMenuItem(
            icon = VectorIcons.LockShield,
            label = "Nueva pestaña de incógnito",
            onClick = { onDismiss(); viewModel.newTab(isIncognito = true) }
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp)
                .height(1.dp)
                .background(colors.surfaceMuted)
        )
        ChromeMenuItem(
            icon = VectorIcons.PuzzleExtension,
            label = "Extensiones (${state.extensions.count { it.enabled }})",
            onClick = { onDismiss(); viewModel.setOverlay(BrowserOverlay.EXTENSIONS) }
        )
        ChromeMenuItem(
            icon = VectorIcons.HistoryClock,
            label = "Historial",
            onClick = { onDismiss(); viewModel.setOverlay(BrowserOverlay.LIBRARY) }
        )
        ChromeMenuItem(
            icon = VectorIcons.DownloadArrow,
            label = "Descargas",
            onClick = { onDismiss(); viewModel.setOverlay(BrowserOverlay.DOWNLOADS) }
        )
        ChromeMenuItem(
            icon = VectorIcons.BookmarkStar,
            label = "Marcadores",
            onClick = { onDismiss(); viewModel.setOverlay(BrowserOverlay.LIBRARY) }
        )
        ChromeMenuItem(
            icon = VectorIcons.BookReader,
            label = "Lista de lectura y Colecciones",
            onClick = { onDismiss(); viewModel.setOverlay(BrowserOverlay.COLLECTIONS) }
        )
        if (state.remoteControlEnabled) {
            ChromeMenuItem(
                icon = VectorIcons.DesktopMonitor,
                label = if (state.connectedRemoteDevice != null) "Control Remoto (${state.connectedRemoteDevice.deviceName})" else "Control Remoto (PC)",
                onClick = {
                    onDismiss()
                    if (state.connectedRemoteDevice != null) {
                        viewModel.setOverlay(BrowserOverlay.REMOTE)
                    } else {
                        viewModel.scanRemoteDesktopDevices()
                        viewModel.setOverlay(BrowserOverlay.REMOTE)
                    }
                }
            )
        }
        ChromeMenuItem(
            icon = VectorIcons.UserAccount,
            label = "Gestor de contraseñas",
            onClick = { onDismiss(); viewModel.setOverlay(BrowserOverlay.PASSWORDS) }
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp)
                .height(1.dp)
                .background(colors.surfaceMuted)
        )
        ChromeMenuItem(
            icon = VectorIcons.ShareIcon,
            label = "Compartir...",
            onClick = { onDismiss(); onSharePage() }
        )
        ChromeMenuItem(
            icon = VectorIcons.SearchLens,
            label = "Buscar en la página",
            onClick = { onDismiss(); viewModel.setOverlay(BrowserOverlay.NONE); viewModel.toggleFindBar() }
        )
        ChromeMenuItem(
            icon = VectorIcons.BookReader,
            label = "Modo Lectura",
            onClick = { onDismiss(); viewModel.setOverlay(BrowserOverlay.NONE); viewModel.openReaderMode() }
        )
        ChromeMenuItem(
            icon = VectorIcons.DesktopMonitor,
            label = "Sitio de escritorio",
            trailingCheck = activeTab.isDesktop,
            onClick = { onDismiss(); viewModel.toggleDesktopForActiveTab() }
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp)
                .height(1.dp)
                .background(colors.surfaceMuted)
        )
        ChromeMenuItem(
            icon = VectorIcons.PlayTriangle,
            label = "YouTube (Integrado)",
            onClick = { onDismiss(); viewModel.openMusicPlayer("youtube") }
        )
        ChromeMenuItem(
            icon = VectorIcons.PlayTriangle,
            label = "YouTube Music (Integrado)",
            onClick = { onDismiss(); viewModel.openMusicPlayer("ytmusic") }
        )
        ChromeMenuItem(
            icon = VectorIcons.Headphones,
            label = "Spotify (Integrado)",
            onClick = { onDismiss(); viewModel.openMusicPlayer("spotify") }
        )
        ChromeMenuItem(
            icon = VectorIcons.Headphones,
            label = "Discord y Escuchar juntos",
            onClick = { onDismiss(); viewModel.setOverlay(BrowserOverlay.SETTINGS) }
        )
        ChromeMenuItem(
            icon = VectorIcons.SettingsSliders,
            label = "Configuración",
            onClick = { onDismiss(); viewModel.setOverlay(BrowserOverlay.SETTINGS) }
        )
    }
}

@Composable
private fun ParrotAndroidHomeScreen(
    state: BrowserUiState,
    viewModel: BrowserViewModel
) {
    val colors = LocalParrotColors.current
    var query by remember { mutableStateOf("") }
    var showCustomize by remember { mutableStateOf(false) }
    var editPins by remember { mutableStateOf(false) }
    var showAddPin by remember { mutableStateOf(false) }
    var newPinTitle by remember { mutableStateOf("") }
    var newPinUrl by remember { mutableStateOf("") }
    var bgUrlInput by remember { mutableStateOf("") }
    val isEdge = state.homeStyle == "edge"

    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.setHomeBgImageFromUri(uri)
    }

    val customBgBitmap = remember(state.homeBgImagePath) {
        if (state.homeBgImagePath.isNotBlank() && File(state.homeBgImagePath).exists()) {
            runCatching { BitmapFactory.decodeFile(state.homeBgImagePath)?.asImageBitmap() }.getOrNull()
        } else null
    }

    val infinite = rememberInfiniteTransition(label = "homeBgAnim")
    val animPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.283185f,
        animationSpec = infiniteRepeatable(tween(9000), RepeatMode.Restart),
        label = "bgPhase"
    )

    val isCustomDarkBg = state.homeBgMode in listOf("aurora", "waves", "particles", "ocean", "forest", "image", "media")
    val heroText = if (isCustomDarkBg) Color(0xFFF8FAFC) else colors.textPrimary
    val heroSub = if (isCustomDarkBg) Color(0xFFCBD5E1) else colors.textSecondary
    val cardSurface = if (isCustomDarkBg) Color(0xCC181B20) else colors.surface

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        // Background Layer (strictly contained inside Home screen only!)
        when (state.homeBgMode) {
            "media" -> {
                if (state.homeBgMediaUrl.isNotBlank()) {
                    val mUrl = state.homeBgMediaUrl
                    val mType = state.homeBgMediaType
                    val muted = state.homeBgMuted
                    val isLocalFile = mUrl.startsWith("file://")
                    val localPath = state.homeBgImagePath
                    val directVideoSrc = when {
                        mType == "video" && isLocalFile && localPath.isNotBlank() && File(localPath).exists() -> localPath
                        mType == "video" && !isLocalFile -> mUrl
                        mType == "youtube" && state.homeBgResolvedVideoUrl.isNotBlank() -> state.homeBgResolvedVideoUrl
                        else -> ""
                    }
                    val isLocalStaticImg = mType == "image" && isLocalFile && !localPath.endsWith(".gif", true) && customBgBitmap != null

                    if (isLocalStaticImg && customBgBitmap != null) {
                        Image(
                            bitmap = customBgBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (directVideoSrc.isNotBlank()) {
                        key(directVideoSrc) {
                            val mpRef = remember { mutableStateOf<android.media.MediaPlayer?>(null) }
                            LaunchedEffect(muted, mpRef.value) {
                                val vol = if (muted) 0f else 1f
                                runCatching { mpRef.value?.setVolume(vol, vol) }
                            }
                            androidx.compose.ui.viewinterop.AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    android.view.TextureView(ctx).apply {
                                        surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                                            private var mp: android.media.MediaPlayer? = null
                                            override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, w: Int, h: Int) {
                                                runCatching {
                                                    val player = android.media.MediaPlayer()
                                                    player.setSurface(android.view.Surface(st))
                                                    player.isLooping = true
                                                    if (directVideoSrc.startsWith("http")) {
                                                        val hdrs = mutableMapOf<String, String>()
                                                        if (state.homeBgResolvedUa.isNotBlank()) hdrs["User-Agent"] = state.homeBgResolvedUa
                                                        player.setDataSource(ctx, Uri.parse(directVideoSrc), hdrs)
                                                    } else {
                                                        player.setDataSource(directVideoSrc)
                                                    }
                                                    player.setOnVideoSizeChangedListener { _, vw, vh ->
                                                        if (vw > 0 && vh > 0 && width > 0 && height > 0) {
                                                            val sx = width.toFloat() / vw
                                                            val sy = height.toFloat() / vh
                                                            val scale = maxOf(sx, sy)
                                                            val mx = android.graphics.Matrix()
                                                            mx.setScale(scale * vw / width, scale * vh / height, width / 2f, height / 2f)
                                                            setTransform(mx)
                                                        }
                                                    }
                                                    player.setOnPreparedListener { p ->
                                                        val vol = if (state.homeBgMuted) 0f else 1f
                                                        p.setVolume(vol, vol)
                                                        p.start()
                                                    }
                                                    player.prepareAsync()
                                                    mp = player
                                                    mpRef.value = player
                                                }
                                            }
                                            override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, w: Int, h: Int) {}
                                            override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean {
                                                runCatching { mp?.stop(); mp?.release() }
                                                mp = null
                                                mpRef.value = null
                                                return true
                                            }
                                            override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) {}
                                        }
                                    }
                                }
                            )
                        }
                    } else {
                        // Local GIF, remote image/GIF, web URL, or YouTube embed fallback
                        key(mUrl, mType, muted) {
                            androidx.compose.ui.viewinterop.AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    android.webkit.WebView(ctx).apply {
                                        setBackgroundColor(android.graphics.Color.BLACK)
                                        isClickable = false
                                        isFocusable = false
                                        isFocusableInTouchMode = false
                                        setOnTouchListener { _, _ -> true }
                                        webViewClient = android.webkit.WebViewClient()
                                        webChromeClient = android.webkit.WebChromeClient()
                                        @Suppress("DEPRECATION")
                                        settings.apply {
                                            javaScriptEnabled = true
                                            domStorageEnabled = true
                                            allowFileAccess = true
                                            allowContentAccess = true
                                            allowFileAccessFromFileURLs = true
                                            allowUniversalAccessFromFileURLs = true
                                            mediaPlaybackRequiresUserGesture = false
                                            loadWithOverviewMode = true
                                            useWideViewPort = true
                                            userAgentString = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                                        }
                                        when {
                                            mType == "web" -> loadUrl(mUrl)
                                            mType == "youtube" -> {
                                                val uri = runCatching { Uri.parse(mUrl) }.getOrNull()
                                                val vid = when {
                                                    uri?.host?.contains("youtu.be") == true -> uri.pathSegments.firstOrNull()
                                                    uri?.path?.contains("/shorts/") == true -> uri.pathSegments.getOrNull(1)
                                                    else -> uri?.getQueryParameter("v")
                                                }.orEmpty()
                                                val mFlag = if (muted) 1 else 0
                                                val html = """
                                                    <!doctype html><html><body style="margin:0;background:#000;overflow:hidden;">
                                                    <iframe src="https://www.youtube-nocookie.com/embed/$vid?autoplay=1&loop=1&playlist=$vid&controls=0&rel=0&playsinline=1&mute=$mFlag" allow="autoplay; encrypted-media" style="position:fixed;top:50%;left:50%;width:177.78vh;min-width:100vw;height:56.25vw;min-height:100vh;transform:translate(-50%,-50%);border:0;"></iframe>
                                                    </body></html>
                                                """.trimIndent()
                                                loadDataWithBaseURL("https://www.youtube-nocookie.com/", html, "text/html", "utf-8", null)
                                            }
                                            isLocalFile && localPath.isNotBlank() -> {
                                                val f = File(localPath)
                                                val baseDir = "file://${f.parent}/"
                                                val html = """
                                                    <!doctype html><html><body style="margin:0;background:#000;overflow:hidden;">
                                                    <img src="${f.name}" style="position:fixed;inset:0;width:100vw;height:100vh;object-fit:cover;" />
                                                    </body></html>
                                                """.trimIndent()
                                                loadDataWithBaseURL(baseDir, html, "text/html", "utf-8", null)
                                            }
                                            else -> {
                                                val html = """
                                                    <!doctype html><html><body style="margin:0;background:#000;overflow:hidden;">
                                                    <img src="$mUrl" style="position:fixed;inset:0;width:100vw;height:100vh;object-fit:cover;" />
                                                    </body></html>
                                                """.trimIndent()
                                                loadDataWithBaseURL("https://localhost/", html, "text/html", "utf-8", null)
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                    Box(modifier = Modifier.fillMaxSize().background(Color(0x4D0B0E12)))
                }
            }
            "image" -> {
                if (customBgBitmap != null) {
                    Image(
                        bitmap = customBgBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(modifier = Modifier.fillMaxSize().background(Color(0x660B0E12)))
                }
            }
            "ocean" -> {
                Box(
                    modifier = Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(Color(0xFF0E293D), Color(0xFF174A66), Color(0xFF0B1C28)))
                    )
                )
            }
            "forest" -> {
                Box(
                    modifier = Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(Color(0xFF102A22), Color(0xFF1B4332), Color(0xFF0B1D17)))
                    )
                )
            }
            "aurora", "waves", "particles" -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = if (state.isDarkTheme || isCustomDarkBg) {
                                listOf(Color(0xFF10161D), Color(0xFF14222D), Color(0xFF0F1419))
                            } else {
                                listOf(Color(0xFFE8F1F8), Color(0xFFDCEBF5), Color(0xFFF2F6FA))
                            }
                        )
                    )
                    val w = size.width
                    val h = size.height
                    when (state.homeBgMode) {
                        "aurora" -> {
                            val x1 = w * (0.28f + 0.18f * kotlin.math.cos(animPhase))
                            val y1 = h * (0.25f + 0.10f * kotlin.math.sin(animPhase))
                            val x2 = w * (0.72f + 0.16f * kotlin.math.sin(animPhase))
                            val y2 = h * (0.62f + 0.12f * kotlin.math.cos(animPhase))
                            drawCircle(
                                brush = Brush.radialGradient(listOf(Color(0x552A7DA8), Color.Transparent), Offset(x1, y1), w * 0.65f),
                                radius = w * 0.65f,
                                center = Offset(x1, y1)
                            )
                            drawCircle(
                                brush = Brush.radialGradient(listOf(Color(0x442E8B6E), Color.Transparent), Offset(x2, y2), w * 0.6f),
                                radius = w * 0.6f,
                                center = Offset(x2, y2)
                            )
                        }
                        "waves" -> {
                            for (i in 0..3) {
                                val cy = h * (0.35f + i * 0.16f) + 26f * kotlin.math.sin(animPhase + i)
                                drawCircle(
                                    color = Color(0x223B82A6),
                                    radius = w * (0.55f + i * 0.1f),
                                    center = Offset(w * 0.5f + 40f * kotlin.math.cos(animPhase + i), cy)
                                )
                            }
                        }
                        "particles" -> {
                            for (i in 0..17) {
                                val px = ((i * 73f + animPhase * 28f * ((i % 3) + 1)) % w)
                                val py = ((i * 119f + kotlin.math.sin(animPhase + i) * 30f + h) % h)
                                drawCircle(
                                    color = Color(0x448CC8E8),
                                    radius = 3.5f + (i % 4) * 1.8f,
                                    center = Offset(px, py)
                                )
                            }
                        }
                    }
                }
            }
            else -> {}
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top actions bar (Rewards / Personalizar)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isEdge) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_parrot),
                            contentDescription = "Parrot",
                            modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp))
                        )
                        Text("Parrot · Inicio", color = heroText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardSurface)
                                .clickable { viewModel.navigateActiveTab("https://rewards.bing.com") }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Rewards", color = heroText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (editPins) colors.primary else cardSurface)
                            .clickable { editPins = !editPins }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            if (editPins) "Listo" else "Editar",
                            color = if (editPins) Color.White else heroText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (showCustomize) colors.primary else cardSurface)
                            .clickable { showCustomize = !showCustomize }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            "Personalizar",
                            color = if (showCustomize) Color.White else heroText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isEdge) 16.dp else 28.dp))

            if (!isEdge) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_parrot),
                    contentDescription = "Parrot",
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp))
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Parrot",
                    color = heroText,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Search pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(cardSurface)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = VectorIcons.SearchLens,
                    contentDescription = null,
                    tint = heroSub,
                    modifier = Modifier.size(20.dp)
                )
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = heroText, fontSize = 15.sp),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = { if (query.isNotBlank()) viewModel.navigateActiveTab(query) }
                    ),
                    decorationBox = { inner ->
                        if (query.isEmpty()) {
                            Text(
                                text = "Buscar en ${state.searchEngine.label} o escribir URL",
                                color = heroSub,
                                fontSize = 14.sp
                            )
                        }
                        inner()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Built-in Music Players (YouTube Music & Spotify)
            Text(
                text = "Reproductores integrados",
                color = heroSub,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            )
            LaunchedEffect(Unit) {
                viewModel.ensureFaviconsForDomains(listOf("youtube.com", "music.youtube.com", "open.spotify.com"))
            }
            val ytFav = state.homeFavicons["youtube.com"]
            val ytmFav = state.homeFavicons["music.youtube.com"]
            val spFav = state.homeFavicons["open.spotify.com"]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xE614151A))
                        .clickable { viewModel.openMusicPlayer("youtube") }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (ytFav != null) {
                        Image(bitmap = ytFav, contentDescription = "YouTube", modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)))
                    } else {
                        Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFFF0000)), contentAlignment = Alignment.Center) {
                            Icon(VectorIcons.PlayTriangle, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                    }
                    Text("YouTube", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xE614151A))
                        .clickable { viewModel.openMusicPlayer("ytmusic") }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (ytmFav != null) {
                        Image(bitmap = ytmFav, contentDescription = "YouTube Music", modifier = Modifier.size(34.dp).clip(CircleShape))
                    } else {
                        Box(modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0xFFFF0033)), contentAlignment = Alignment.Center) {
                            Icon(VectorIcons.PlayTriangle, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                    }
                    Text("YT Music", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xE614151A))
                        .clickable { viewModel.openMusicPlayer("spotify") }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (spFav != null) {
                        Image(bitmap = spFav, contentDescription = "Spotify", modifier = Modifier.size(34.dp).clip(CircleShape))
                    } else {
                        Box(modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF1ED760)), contentAlignment = Alignment.Center) {
                            Icon(VectorIcons.Headphones, contentDescription = null, tint = Color(0xFF050505), modifier = Modifier.size(16.dp))
                        }
                    }
                    Text("Spotify", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Pinned sites grid with real website favicons + Pin/Unpin
            val sites = state.pinnedSites
            val rows = sites.chunked(4)
            rows.forEach { rowBms ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowBms.forEach { bm ->
                        val host = runCatching { Uri.parse(bm.url).host.orEmpty() }.getOrDefault("")
                        val fav = state.homeFavicons[host]
                        Box(modifier = Modifier.weight(1f)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isEdge || isCustomDarkBg) cardSurface else Color.Transparent)
                                    .clickable { viewModel.navigateActiveTab(bm.url) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(if (isEdge) 12.dp else 22.dp))
                                        .background(if (isCustomDarkBg) Color(0xFF232830) else colors.surfaceMuted),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (fav != null) {
                                        Image(
                                            bitmap = fav,
                                            contentDescription = bm.title,
                                            modifier = Modifier.size(26.dp).clip(RoundedCornerShape(6.dp))
                                        )
                                    } else {
                                        Text(
                                            text = bm.title.take(1).uppercase(),
                                            color = colors.primary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Text(
                                    text = bm.title,
                                    color = heroText,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (editPins) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(2.dp)
                                        .size(20.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFFDC2626))
                                        .clickable { viewModel.unpinHomeSite(bm.url) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = VectorIcons.CloseIcon,
                                        contentDescription = "Desanclar",
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                    repeat(4 - rowBms.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // "+ Anclar sitio" button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardSurface)
                        .clickable { showAddPin = !showAddPin }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text("+ Anclar sitio", color = heroText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            AnimatedVisibility(visible = showAddPin) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.surface)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Anclar acceso directo", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    BasicTextField(
                        value = newPinTitle,
                        onValueChange = { newPinTitle = it },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.5.sp),
                        cursorBrush = SolidColor(colors.primary),
                        decorationBox = { inner ->
                            Box(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surfaceMuted).padding(10.dp)
                            ) {
                                if (newPinTitle.isEmpty()) Text("Nombre (ej. Spotify)", color = colors.textSecondary, fontSize = 13.sp)
                                inner()
                            }
                        }
                    )
                    BasicTextField(
                        value = newPinUrl,
                        onValueChange = { newPinUrl = it },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.5.sp),
                        cursorBrush = SolidColor(colors.primary),
                        decorationBox = { inner ->
                            Box(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surfaceMuted).padding(10.dp)
                            ) {
                                if (newPinUrl.isEmpty()) Text("URL (ej. https://open.spotify.com)", color = colors.textSecondary, fontSize = 13.sp)
                                inner()
                            }
                        }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FlatButton(
                            modifier = Modifier.weight(1f),
                            text = "Cancelar",
                            icon = VectorIcons.CloseIcon,
                            bg = colors.surfaceMuted,
                            fg = colors.textPrimary,
                            onClick = { showAddPin = false }
                        )
                        FlatButton(
                            modifier = Modifier.weight(1f),
                            text = "Anclar",
                            icon = VectorIcons.BookmarkStar,
                            bg = colors.primary,
                            fg = Color.White,
                            onClick = {
                                if (newPinUrl.isNotBlank()) {
                                    viewModel.pinHomeSite(newPinTitle, newPinUrl)
                                    newPinTitle = ""
                                    newPinUrl = ""
                                    showAddPin = false
                                }
                            }
                        )
                    }
                }
            }

            // Personalizar Inicio panel (Themes, Animated Backgrounds, Gallery Image, Chrome/Edge style)
            AnimatedVisibility(visible = showCustomize) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.surface)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Personalizar Inicio de Parrot", color = colors.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)

                    Text("Estilo de inicio", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("chrome" to "Chrome", "edge" to "Edge").forEach { (key, label) ->
                            val sel = state.homeStyle == key
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) colors.primarySoft else colors.surfaceMuted)
                                    .clickable { viewModel.setHomeStyle(key) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, color = if (sel) colors.primary else colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Text("Fondo del menú principal", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    val bgModes = listOf(
                        "aurora" to "Aurora",
                        "waves" to "Ondas",
                        "particles" to "Partículas",
                        "ocean" to "Océano",
                        "forest" to "Bosque",
                        "solid" to "Sólido"
                    )
                    bgModes.chunked(3).forEach { r ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            r.forEach { (id, lbl) ->
                                val sel = state.homeBgMode == id
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) colors.primarySoft else colors.surfaceMuted)
                                        .clickable { viewModel.setHomeBgMode(id) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(lbl, color = if (sel) colors.primary else colors.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    FlatButton(
                        modifier = Modifier.fillMaxWidth(),
                        text = "Subir video, GIF o imagen",
                        icon = VectorIcons.PlusIcon,
                        bg = colors.surfaceMuted,
                        fg = colors.textPrimary,
                        onClick = { bgPicker.launch(arrayOf("image/*", "video/*")) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicTextField(
                            value = bgUrlInput,
                            onValueChange = { bgUrlInput = it },
                            singleLine = true,
                            textStyle = TextStyle(color = colors.textPrimary, fontSize = 12.5.sp),
                            cursorBrush = SolidColor(colors.primary),
                            decorationBox = { inner ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.surfaceMuted)
                                        .padding(horizontal = 10.dp, vertical = 9.dp)
                                ) {
                                    if (bgUrlInput.isEmpty()) Text("Enlace YouTube, video, GIF o web...", color = colors.textSecondary, fontSize = 12.sp)
                                    inner()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.primary)
                                .clickable {
                                    if (bgUrlInput.isNotBlank()) {
                                        viewModel.setHomeBgFromUrl(bgUrlInput)
                                        bgUrlInput = ""
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Text("Usar", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (state.homeBgMuted) colors.surfaceMuted else colors.primarySoft)
                            .clickable { viewModel.setHomeBgMuted(!state.homeBgMuted) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Sonido del fondo (solo fondo)",
                            color = if (state.homeBgMuted) colors.textPrimary else colors.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (state.homeBgMuted) "Apagado" else "Encendido",
                            color = if (state.homeBgMuted) colors.textSecondary else colors.primary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (!state.homeBgOrientationHint.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.primarySoft)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                state.homeBgOrientationHint,
                                color = colors.primary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Text("Tema de barra superior (Chrome / Edge)", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    val themes = listOf(
                        Triple("default", "Base", 0L),
                        Triple("ocean", "Océano", 0xFF14384E),
                        Triple("forest", "Bosque", 0xFF173A2E),
                        Triple("graphite", "Grafito", 0xFF23262C),
                        Triple("sky", "Cielo", 0xFF224E6E),
                        Triple("rose", "Rosa", 0xFF5A2A3B)
                    )
                    themes.chunked(3).forEach { r ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            r.forEach { (tid, lbl, hex) ->
                                val sel = state.homeThemeId == tid
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) colors.primarySoft else colors.surfaceMuted)
                                        .clickable { viewModel.setHomeTheme(tid, hex) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(lbl, color = if (sel) colors.primary else colors.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ChromeMenuItem(
    icon: ImageVector,
    label: String,
    trailingCheck: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalParrotColors.current
    DropdownMenuItem(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        text = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = label,
                        color = colors.textPrimary,
                        fontSize = 15.sp
                    )
                }
                if (trailingCheck) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Icon(
                        imageVector = VectorIcons.CheckMark,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        onClick = onClick
    )
}

@Composable
private fun ToolbarIconButton(
    icon: ImageVector,
    enabled: Boolean = true,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalParrotColors.current
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) colors.primarySoft else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = when {
                active -> colors.primary
                enabled -> colors.textPrimary
                else -> colors.textSecondary.copy(alpha = 0.35f)
            },
            modifier = Modifier.size(20.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabsOverlay(
    state: BrowserUiState,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onDuplicateTab: (String) -> Unit,
    onToggleMute: (String) -> Unit,
    onCloseOtherTabs: () -> Unit,
    onNewTab: () -> Unit,
    onNewIncognito: () -> Unit,
    onReopenClosed: () -> Unit,
    onOpenQr: (String) -> Unit,
    onSaveToReadingList: (String, String) -> Unit,
    onDone: () -> Unit
) {
    val colors = LocalParrotColors.current
    var tabSearch by remember { mutableStateOf("") }
    var longPressedTab by remember { mutableStateOf<BrowserTab?>(null) }
    val filteredTabs = remember(state.tabs, tabSearch) {
        val q = tabSearch.trim().lowercase()
        if (q.isEmpty()) state.tabs
        else state.tabs.filter { it.title.lowercase().contains(q) || it.url.lowercase().contains(q) }
    }
    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .padding(12.dp)
    ) {
        // Chrome-style Tab Grid Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlatButton(
                modifier = Modifier.weight(1f),
                text = "Nueva pestaña",
                icon = VectorIcons.PlusIcon,
                bg = colors.primarySoft,
                fg = colors.primary,
                onClick = onNewTab
            )
            FlatButton(
                text = "Incógnito",
                icon = VectorIcons.LockShield,
                bg = colors.surfaceMuted,
                fg = colors.textPrimary,
                onClick = onNewIncognito
            )
            SmallSquareIcon(VectorIcons.CloseIcon, colors.surfaceMuted, colors.textPrimary, onDone)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceMuted)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(VectorIcons.SearchLens, null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                BasicTextField(
                    value = tabSearch,
                    onValueChange = { tabSearch = it },
                    singleLine = true,
                    textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.sp),
                    cursorBrush = SolidColor(colors.primary),
                    decorationBox = { inner ->
                        if (tabSearch.isEmpty()) {
                            Text("Buscar entre ${state.tabs.size} pestaña(s)...", color = colors.textSecondary, fontSize = 13.sp)
                        }
                        inner()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            if (state.tabs.size > 1) {
                FlatButton(
                    text = "Cerrar otras",
                    icon = VectorIcons.TrashBin,
                    bg = colors.dangerSoft,
                    fg = colors.danger,
                    onClick = onCloseOtherTabs
                )
            }
        }
        if (state.closedTabs.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            FlatButton(
                modifier = Modifier.fillMaxWidth(),
                text = "Reabrir última pestaña cerrada",
                icon = VectorIcons.ReloadIcon,
                bg = colors.secondarySoft,
                fg = colors.secondary,
                onClick = onReopenClosed
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        // Chrome 2-Column Tab Grid with frozen static page previews
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            gridItems(filteredTabs, key = { it.id }) { tab ->
                val isCurrent = tab.id == state.activeTabId
                val preview = state.tabPreviews[tab.id]
                val domain = tab.url
                    .removePrefix("https://")
                    .removePrefix("http://")
                    .substringBefore("/")
                    .ifBlank { tab.url }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isCurrent) colors.primarySoft else colors.surface)
                        .combinedClickable(
                            onClick = { onSelectTab(tab.id) },
                            onLongClick = { longPressedTab = tab }
                        )
                ) {
                    // Chrome-style tab card header (icon + title + close button)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isCurrent) colors.primarySoft else colors.surfaceMuted)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val tabLoadingSpin = if (tab.isLoading) {
                            val inf = rememberInfiniteTransition(label = "tabCardSpin_${tab.id}")
                            inf.animateFloat(
                                initialValue = 0f,
                                targetValue = 360f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(durationMillis = 820, easing = LinearEasing),
                                    repeatMode = RepeatMode.Restart
                                ),
                                label = "tabSpinAngle"
                            ).value
                        } else 0f
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    if (isCurrent) colors.primary.copy(alpha = 0.16f)
                                    else colors.surface
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (tab.isLoading) {
                                Canvas(modifier = Modifier.fillMaxSize().padding(1.dp)) {
                                    drawArc(
                                        color = colors.primary,
                                        startAngle = tabLoadingSpin,
                                        sweepAngle = 225f,
                                        useCenter = false,
                                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }
                            }
                            if (tab.isIncognito) {
                                Icon(
                                    imageVector = VectorIcons.LockShield,
                                    contentDescription = null,
                                    tint = if (isCurrent) colors.primary else colors.textSecondary,
                                    modifier = Modifier.size(if (tab.isLoading) 10.dp else 12.dp)
                                )
                            } else {
                                Image(
                                    painter = painterResource(R.drawable.ic_launcher_parrot),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(if (tab.isLoading) 12.dp else 14.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }
                        Text(
                            text = if (tab.isIncognito) "Incógnito" else tab.title.ifBlank { domain },
                            color = if (isCurrent) colors.primary else colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(colors.surface.copy(alpha = 0.7f))
                                .clickable { onCloseTab(tab.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = VectorIcons.CloseIcon,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }

                    // Static webpage preview thumbnail (no reload)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(colors.bg),
                        contentAlignment = Alignment.Center
                    ) {
                        if (preview != null) {
                            Image(
                                bitmap = preview,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.surface.copy(alpha = 0.88f))
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = domain,
                                    color = colors.textPrimary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (tab.isIncognito) {
                                    Icon(
                                        imageVector = VectorIcons.LockShield,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(R.drawable.ic_launcher_parrot),
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                }
                                Text(
                                    text = domain,
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    // Quick mobile tab actions strip (Pin, Mute, Duplicate)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceMuted.copy(alpha = 0.8f))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (tab.isPinned) colors.primarySoft else Color.Transparent)
                                .clickable { onTogglePin(tab.id) }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (tab.isPinned) "Fijada" else "Fijar",
                                color = if (tab.isPinned) colors.primary else colors.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (tab.isMuted) colors.dangerSoft else Color.Transparent)
                                .clickable { onToggleMute(tab.id) }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (tab.isMuted) "Silenc." else "Audio",
                                color = if (tab.isMuted) colors.danger else colors.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onDuplicateTab(tab.id) }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Duplicar",
                                color = colors.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
    val ctxTab = longPressedTab
    if (ctxTab != null) {
        val ctxDomain = ctxTab.url.removePrefix("https://").removePrefix("http://").substringBefore("/").ifBlank { ctxTab.url }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.48f))
                .clickable { longPressedTab = null },
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(colors.surface)
                    .clickable(enabled = false) {}
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ctxTab.title.ifBlank { ctxDomain },
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = ctxDomain,
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    SmallSquareIcon(VectorIcons.CloseIcon, colors.surfaceMuted, colors.textPrimary) {
                        longPressedTab = null
                    }
                }
                FlatButton(
                    modifier = Modifier.fillMaxWidth(),
                    text = "Generar código QR de esta pestaña",
                    icon = VectorIcons.ShareIcon,
                    bg = colors.primarySoft,
                    fg = colors.primary,
                    onClick = {
                        val u = ctxTab.url
                        longPressedTab = null
                        onOpenQr(u)
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FlatButton(
                        modifier = Modifier.weight(1f),
                        text = if (ctxTab.isPinned) "Desfijar" else "Fijar pestaña",
                        icon = VectorIcons.BookmarkStar,
                        bg = colors.surfaceMuted,
                        fg = colors.textPrimary,
                        onClick = {
                            onTogglePin(ctxTab.id)
                            longPressedTab = null
                        }
                    )
                    FlatButton(
                        modifier = Modifier.weight(1f),
                        text = if (ctxTab.isMuted) "Activar audio" else "Silenciar",
                        icon = VectorIcons.Headphones,
                        bg = colors.surfaceMuted,
                        fg = colors.textPrimary,
                        onClick = {
                            onToggleMute(ctxTab.id)
                            longPressedTab = null
                        }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FlatButton(
                        modifier = Modifier.weight(1f),
                        text = "Duplicar",
                        icon = VectorIcons.PlusIcon,
                        bg = colors.surfaceMuted,
                        fg = colors.textPrimary,
                        onClick = {
                            onDuplicateTab(ctxTab.id)
                            longPressedTab = null
                        }
                    )
                    FlatButton(
                        modifier = Modifier.weight(1f),
                        text = "Lista de lectura",
                        icon = VectorIcons.BookReader,
                        bg = colors.surfaceMuted,
                        fg = colors.textPrimary,
                        onClick = {
                            onSaveToReadingList(ctxTab.title.ifBlank { ctxDomain }, ctxTab.url)
                            longPressedTab = null
                        }
                    )
                }
                FlatButton(
                    modifier = Modifier.fillMaxWidth(),
                    text = "Cerrar pestaña",
                    icon = VectorIcons.TrashBin,
                    bg = colors.dangerSoft,
                    fg = colors.danger,
                    onClick = {
                        onCloseTab(ctxTab.id)
                        longPressedTab = null
                    }
                )
            }
        }
    }
    }
}

@Composable
private fun CollectionsAndReadingOverlay(
    state: BrowserUiState,
    viewModel: BrowserViewModel,
    onBack: () -> Unit
) {
    val colors = LocalParrotColors.current
    var activeTab by remember { mutableStateOf(0) } // 0 = Reading List, 1 = Collections
    var newColName by remember { mutableStateOf("") }
    var noteForColId by remember { mutableStateOf<String?>(null) }
    var noteDraft by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        ChromeSubScreenHeader(title = "Lectura y Colecciones", onBack = onBack)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlatButton(
                modifier = Modifier.weight(1f),
                text = "Lista de lectura (${state.readingList.size})",
                icon = VectorIcons.BookReader,
                bg = if (activeTab == 0) colors.primary else colors.surfaceMuted,
                fg = if (activeTab == 0) colors.onPrimary else colors.textPrimary,
                onClick = { activeTab = 0 }
            )
            FlatButton(
                modifier = Modifier.weight(1f),
                text = "Colecciones (${state.collections.size})",
                icon = VectorIcons.BookmarkStar,
                bg = if (activeTab == 1) colors.primary else colors.surfaceMuted,
                fg = if (activeTab == 1) colors.onPrimary else colors.textPrimary,
                onClick = { activeTab = 1 }
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (activeTab == 0) {
                item {
                    FlatButton(
                        modifier = Modifier.fillMaxWidth(),
                        text = "Guardar página actual para leer después",
                        icon = VectorIcons.PlusIcon,
                        bg = colors.primarySoft,
                        fg = colors.primary,
                        onClick = { viewModel.addCurrentToReadingList() }
                    )
                }
                if (state.readingList.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surface).padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Tu lista de lectura está vacía", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Guarda artículos y páginas para leerlos más tarde.", color = colors.textSecondary, fontSize = 12.sp)
                        }
                    }
                } else {
                    items(state.readingList, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .clickable {
                                    viewModel.navigateActiveTab(item.url)
                                    onBack()
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title.ifBlank { item.url },
                                    color = if (item.read) colors.textSecondary else colors.textPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(item.url, color = colors.textSecondary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FlatButton(
                                text = if (item.read) "Leído" else "Marcar",
                                icon = VectorIcons.CheckMark,
                                bg = if (item.read) colors.surfaceMuted else colors.primarySoft,
                                fg = if (item.read) colors.textSecondary else colors.primary,
                                onClick = { viewModel.toggleReadingListRead(item.id) }
                            )
                            SmallSquareIcon(VectorIcons.TrashBin, colors.dangerSoft, colors.danger) {
                                viewModel.removeReadingListItem(item.id)
                            }
                        }
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surfaceMuted)
                                .padding(horizontal = 12.dp, vertical = 11.dp)
                        ) {
                            BasicTextField(
                                value = newColName,
                                onValueChange = { newColName = it },
                                singleLine = true,
                                textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.5.sp),
                                cursorBrush = SolidColor(colors.primary),
                                decorationBox = { inner ->
                                    if (newColName.isEmpty()) Text("Nueva colección (ej. Trabajo)...", color = colors.textSecondary, fontSize = 13.5.sp)
                                    inner()
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        FlatButton(
                            text = "Crear",
                            icon = VectorIcons.PlusIcon,
                            bg = colors.primary,
                            fg = colors.onPrimary,
                            onClick = {
                                if (newColName.isNotBlank()) {
                                    viewModel.createCollection(newColName)
                                    newColName = ""
                                }
                            }
                        )
                    }
                }
                if (state.collections.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surface).padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Aún no tienes colecciones", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Agrupa enlaces y notas rápidas como en Edge.", color = colors.textSecondary, fontSize = 12.sp)
                        }
                    }
                } else {
                    items(state.collections, key = { it.id }) { col ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.surface)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${col.name} (${col.items.size})", color = colors.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                SmallSquareIcon(VectorIcons.TrashBin, colors.dangerSoft, colors.danger) {
                                    viewModel.deleteCollection(col.id)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                FlatButton(
                                    modifier = Modifier.weight(1f),
                                    text = "+ Página",
                                    icon = VectorIcons.PlusIcon,
                                    bg = colors.primarySoft,
                                    fg = colors.primary,
                                    onClick = { viewModel.addCurrentPageToCollection(col.id) }
                                )
                                FlatButton(
                                    modifier = Modifier.weight(1f),
                                    text = "+ Nota",
                                    icon = VectorIcons.BookReader,
                                    bg = colors.surfaceMuted,
                                    fg = colors.textPrimary,
                                    onClick = { noteForColId = if (noteForColId == col.id) null else col.id }
                                )
                                if (col.items.any { it.kind == "link" }) {
                                    FlatButton(
                                        text = "Abrir",
                                        icon = VectorIcons.TabsGrid,
                                        bg = colors.secondarySoft,
                                        fg = colors.secondary,
                                        onClick = { viewModel.openAllInCollection(col.id) }
                                    )
                                }
                            }
                            if (noteForColId == col.id) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(colors.surfaceMuted)
                                            .padding(horizontal = 10.dp, vertical = 9.dp)
                                    ) {
                                        BasicTextField(
                                            value = noteDraft,
                                            onValueChange = { noteDraft = it },
                                            singleLine = true,
                                            textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.sp),
                                            cursorBrush = SolidColor(colors.primary),
                                            decorationBox = { inner ->
                                                if (noteDraft.isEmpty()) Text("Escribe una nota...", color = colors.textSecondary, fontSize = 13.sp)
                                                inner()
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    FlatButton(
                                        text = "Guardar",
                                        icon = VectorIcons.CheckMark,
                                        bg = colors.primary,
                                        fg = colors.onPrimary,
                                        onClick = {
                                            if (noteDraft.isNotBlank()) {
                                                viewModel.addNoteToCollection(col.id, noteDraft)
                                                noteDraft = ""
                                                noteForColId = null
                                            }
                                        }
                                    )
                                }
                            }
                            col.items.forEach { it ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.surfaceMuted)
                                        .clickable(enabled = it.kind == "link") {
                                            viewModel.navigateActiveTab(it.url)
                                            onBack()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (it.kind == "note") it.note else it.title.ifBlank { it.url },
                                            color = colors.textPrimary,
                                            fontSize = 12.5.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (it.kind == "link") {
                                            Text(it.url, color = colors.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    SmallSquareIcon(VectorIcons.CloseIcon, colors.surface, colors.textSecondary) {
                                        viewModel.removeCollectionItem(col.id, it.id)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChromeSubScreenHeader(
    title: String,
    onBack: () -> Unit
) {
    val colors = LocalParrotColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surfaceMuted)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = VectorIcons.BackArrow,
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ExtensionsOverlay(
    state: BrowserUiState,
    onBack: () -> Unit,
    onPickFile: () -> Unit,
    onPickFolder: () -> Unit,
    onToggleDevMode: (Boolean) -> Unit,
    onOpenPopup: (com.parrot.browser.ExtensionInfo) -> Unit,
    onReloadExt: (com.parrot.browser.ExtensionInfo) -> Unit,
    onOpenChromeStore: () -> Unit,
    onOpenEdgeStore: () -> Unit,
    onToggleExt: (String, Boolean) -> Unit,
    onRemoveExt: (String) -> Unit
) {
    val colors = LocalParrotColors.current
    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        ChromeSubScreenHeader(title = "Extensiones", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surface)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Extensiones de Parrot (Rust)",
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "AdDock integrada por defecto · MV2/MV3",
                            color = colors.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                ToggleRow(
                    title = "Modo desarrollador",
                    checked = state.developerMode,
                    onCheckedChange = onToggleDevMode
                )

                FlatButton(
                    modifier = Modifier.fillMaxWidth(),
                    text = "Importar extensión (.crx o .zip)",
                    icon = VectorIcons.DownloadArrow,
                    bg = colors.primarySoft,
                    fg = colors.primary,
                    onClick = onPickFile
                )

                if (state.developerMode) {
                    FlatButton(
                        modifier = Modifier.fillMaxWidth(),
                        text = "Cargar descomprimida (carpeta)",
                        icon = VectorIcons.PuzzleExtension,
                        bg = colors.secondarySoft,
                        fg = colors.secondary,
                        onClick = onPickFolder
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlatButton(
                        modifier = Modifier.weight(1f),
                        text = "Chrome Store",
                        icon = VectorIcons.PuzzleExtension,
                        bg = colors.surfaceMuted,
                        fg = colors.textPrimary,
                        onClick = onOpenChromeStore
                    )
                    FlatButton(
                        modifier = Modifier.weight(1f),
                        text = "Edge Add-ons",
                        icon = VectorIcons.PuzzleExtension,
                        bg = colors.surfaceMuted,
                        fg = colors.textPrimary,
                        onClick = onOpenEdgeStore
                    )
                }
            }
        }

        if (state.extensions.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface)
                        .padding(22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No hay extensiones instaladas todavía.",
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            items(state.extensions, key = { it.id }) { ext ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${ext.name} v${ext.version}",
                                color = colors.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "MV${ext.manifestVersion} · ${ext.contentScriptCount} script(s)",
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = ext.enabled,
                            onCheckedChange = { onToggleExt(ext.id, it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onPrimary,
                                checkedTrackColor = colors.primary,
                                uncheckedThumbColor = colors.textSecondary,
                                uncheckedTrackColor = colors.surfaceMuted,
                                uncheckedBorderColor = Color.Transparent
                            )
                        )
                    }

                    if (state.developerMode) {
                        Text(
                            text = "ID: ${ext.id} · Permisos: ${ext.permissions.joinToString(", ").ifBlank { "ninguno" }}",
                            color = colors.textSecondary,
                            fontSize = 11.sp
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (ext.popupPath != null) {
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Abrir panel",
                                icon = VectorIcons.SettingsSliders,
                                bg = colors.primarySoft,
                                fg = colors.primary,
                                onClick = { onOpenPopup(ext) }
                            )
                        }
                        if (state.developerMode) {
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Recargar",
                                icon = VectorIcons.ReloadIcon,
                                bg = colors.surfaceMuted,
                                fg = colors.textPrimary,
                                onClick = { onReloadExt(ext) }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.dangerSoft)
                                .clickable { onRemoveExt(ext.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = VectorIcons.TrashBin,
                                contentDescription = null,
                                tint = colors.danger,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun PasswordsOverlay(
    state: BrowserUiState,
    viewModel: BrowserViewModel,
    onBack: () -> Unit
) {
    val colors = LocalParrotColors.current
    val context = LocalContext.current
    var site by remember { mutableStateOf(state.activeTab.url.removePrefix("https://").removePrefix("http://").substringBefore("/")) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var revealedIds by remember { mutableStateOf(setOf<String>()) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedDomain by remember { mutableStateOf<String?>(null) }
    var showAddForm by remember { mutableStateOf(false) }

    val csvPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importPasswordsFromCsvUri(uri)
    }

    fun normalizeDomain(raw: String): String {
        var h = raw.trim().lowercase().removePrefix("https://").removePrefix("http://").substringBefore("/").substringBefore(":")
        h = h.replace(Regex("^(www\\.|m\\.|mobile\\.|accounts\\.|account\\.|login\\.|signin\\.|auth\\.|id\\.|mail\\.)"), "")
        val parts = h.split('.').filter { it.isNotBlank() }
        if (parts.size > 2) {
            val last2 = parts.takeLast(2).joinToString(".")
            val multiTld = setOf("co.uk", "com.mx", "com.ar", "com.co", "com.pe", "com.br", "com.es", "org.uk", "com.au")
            return if (last2 in multiTld && parts.size >= 3) parts.takeLast(3).joinToString(".") else last2
        }
        return h.ifBlank { "otros" }
    }

    fun prettySite(dom: String): String {
        val base = dom.substringBefore(".").ifBlank { dom }
        return base.replaceFirstChar { it.uppercase() }
    }

    val grouped = remember(state.credentials) {
        state.credentials.groupBy { normalizeDomain(it.site) }.toSortedMap()
    }
    LaunchedEffect(grouped.keys) {
        if (grouped.isNotEmpty()) viewModel.ensureFaviconsForDomains(grouped.keys.toList())
    }
    val filteredDomains = remember(grouped, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) grouped.keys.toList()
        else grouped.keys.filter { dom ->
            dom.contains(q) || grouped[dom].orEmpty().any { c ->
                c.site.lowercase().contains(q) || c.username.lowercase().contains(q) || c.note.lowercase().contains(q)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        val curDom = selectedDomain
        ChromeSubScreenHeader(
            title = if (curDom != null) prettySite(curDom) else "Gestor de contraseñas",
            onBack = { if (curDom != null) selectedDomain = null else onBack() }
        )

        if (curDom != null && grouped.containsKey(curDom)) {
            val items = grouped[curDom].orEmpty()
            val fav = state.homeFavicons[curDom]
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surface)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceMuted),
                            contentAlignment = Alignment.Center
                        ) {
                            if (fav != null) {
                                Image(bitmap = fav, contentDescription = curDom, modifier = Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)))
                            } else {
                                Text(prettySite(curDom).take(1), color = colors.primary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(prettySite(curDom), color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("$curDom · ${items.size} ${if (items.size == 1) "cuenta" else "cuentas"}", color = colors.textSecondary, fontSize = 12.sp)
                        }
                    }
                }
                items(items, key = { it.id }) { cred ->
                    val revealed = revealedIds.contains(cred.id)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surface)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(cred.username, color = colors.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(cred.site, color = colors.textSecondary, fontSize = 11.5.sp)
                        Text(
                            text = if (revealed) cred.password else "••••••••••••",
                            color = colors.textPrimary,
                            fontSize = 13.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Autocompletar",
                                icon = VectorIcons.CheckMark,
                                bg = colors.primarySoft,
                                fg = colors.primary,
                                onClick = { viewModel.autofillCredential(cred) }
                            )
                            FlatButton(
                                text = if (revealed) "Ocultar" else "Ver",
                                icon = VectorIcons.LockShield,
                                bg = colors.surfaceMuted,
                                fg = colors.textPrimary,
                                onClick = { revealedIds = if (revealed) revealedIds - cred.id else revealedIds + cred.id }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Copiar usuario",
                                icon = VectorIcons.UserAccount,
                                bg = colors.surfaceMuted,
                                fg = colors.textPrimary,
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("username", cred.username))
                                }
                            )
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Copiar clave",
                                icon = VectorIcons.LockShield,
                                bg = colors.surfaceMuted,
                                fg = colors.textPrimary,
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("password", cred.password))
                                }
                            )
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.dangerSoft)
                                    .clickable { viewModel.deleteCredential(cred.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(imageVector = VectorIcons.TrashBin, contentDescription = "Borrar", tint = colors.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surface)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BorderlessInputField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "Buscar sitio o correo (${grouped.size} sitios · ${state.credentials.size} claves)"
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Importar CSV",
                                icon = VectorIcons.DownloadArrow,
                                bg = colors.primarySoft,
                                fg = colors.primary,
                                onClick = { csvPicker.launch(arrayOf("text/*", "text/csv", "application/csv", "*/*")) }
                            )
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = if (showAddForm) "Cerrar" else "+ Agregar",
                                icon = VectorIcons.PlusIcon,
                                bg = colors.surfaceMuted,
                                fg = colors.textPrimary,
                                onClick = { showAddForm = !showAddForm }
                            )
                        }
                    }
                }

                if (showAddForm) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.surface)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Guardar nueva contraseña", color = colors.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                            BorderlessInputField(value = site, onValueChange = { site = it }, placeholder = "Sitio web (ej. google.com)")
                            BorderlessInputField(value = username, onValueChange = { username = it }, placeholder = "Usuario o correo")
                            BorderlessInputField(value = password, onValueChange = { password = it }, placeholder = "Contraseña", isPassword = true)
                            BorderlessInputField(value = note, onValueChange = { note = it }, placeholder = "Nota (opcional)")
                            FlatButton(
                                modifier = Modifier.fillMaxWidth(),
                                text = "Guardar credencial",
                                icon = VectorIcons.LockShield,
                                bg = colors.primary,
                                fg = colors.onPrimary,
                                onClick = {
                                    viewModel.addCredential(site, username, password, note)
                                    username = ""
                                    password = ""
                                    note = ""
                                    showAddForm = false
                                }
                            )
                        }
                    }
                }

                if (filteredDomains.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .padding(22.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (state.credentials.isEmpty()) "Bóveda vacía. Importa tu CSV de Edge/Chrome/Firefox/Opera o agrega una cuenta." else "Sin resultados para tu búsqueda.",
                                color = colors.textSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                } else {
                    items(filteredDomains, key = { it }) { dom ->
                        val list = grouped[dom].orEmpty()
                        val fav = state.homeFavicons[dom]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .clickable { selectedDomain = dom }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(colors.surfaceMuted),
                                contentAlignment = Alignment.Center
                            ) {
                                if (fav != null) {
                                    Image(bitmap = fav, contentDescription = dom, modifier = Modifier.size(24.dp).clip(RoundedCornerShape(5.dp)))
                                } else {
                                    Text(prettySite(dom).take(1), color = colors.primary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(prettySite(dom), color = colors.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "$dom · ${list.size} ${if (list.size == 1) "cuenta" else "cuentas"}",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(imageVector = VectorIcons.ForwardArrow, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BorderlessInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isPassword: Boolean = false
) {
    val colors = LocalParrotColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceMuted)
            .padding(horizontal = 12.dp, vertical = 11.dp)
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, color = colors.textSecondary, fontSize = 13.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
            textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.sp),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LibraryOverlay(
    state: BrowserUiState,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onBookmarkCurrent: () -> Unit,
    onClearHistory: () -> Unit
) {
    val colors = LocalParrotColors.current
    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        ChromeSubScreenHeader(title = "Marcadores e Historial", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FlatButton(
                    modifier = Modifier.weight(1f),
                    text = "Guardar página actual",
                    icon = VectorIcons.BookmarkStar,
                    bg = colors.primarySoft,
                    fg = colors.primary,
                    onClick = onBookmarkCurrent
                )
                FlatButton(
                    modifier = Modifier.weight(1f),
                    text = "Limpiar historial",
                    icon = VectorIcons.TrashBin,
                    bg = colors.surfaceMuted,
                    fg = colors.textPrimary,
                    onClick = onClearHistory
                )
            }
        }

        item {
            Text(
                text = "Marcadores y Accesos Rápidos",
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        items(state.bookmarks) { bm ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface)
                    .clickable { onOpenUrl(bm.url) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = VectorIcons.BookmarkStar,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(bm.title, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(bm.url, color = colors.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        if (state.history.isNotEmpty()) {
            item {
                Text(
                    text = "Historial reciente",
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(state.history.take(25)) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface)
                        .clickable { onOpenUrl(item.url) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = VectorIcons.HistoryClock,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, color = colors.textPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(item.url, color = colors.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    }
}

private data class FileVisualInfo(
    val category: DownloadCategory,
    val icon: ImageVector,
    val extBadge: String,
    val color: Color
)

private fun downloadFileVisual(fileName: String, mimeType: String, primary: Color): FileVisualInfo {
    val ext = fileName.substringAfterLast('.', "").lowercase()
    val mime = mimeType.lowercase()
    return when {
        ext in listOf("apk", "xapk", "apks") || mime.contains("android.package") ->
            FileVisualInfo(DownloadCategory.APK, VectorIcons.PuzzleExtension, "APK", Color(0xFF288E56))
        ext in listOf("mp3", "m4a", "wav", "flac", "opus", "ogg", "aac") || mime.startsWith("audio/") ->
            FileVisualInfo(DownloadCategory.AUDIO, VectorIcons.Headphones, ext.uppercase().ifBlank { "AUD" }, Color(0xFF288E56))
        ext in listOf("mp4", "mkv", "webm", "mov", "avi") || mime.startsWith("video/") ->
            FileVisualInfo(DownloadCategory.VIDEO, VectorIcons.PipWindow, ext.uppercase().ifBlank { "VID" }, Color(0xFF3A6B88))
        ext in listOf("png", "jpg", "jpeg", "webp", "gif", "svg") || mime.startsWith("image/") ->
            FileVisualInfo(DownloadCategory.IMAGES, VectorIcons.BookReader, ext.uppercase().ifBlank { "IMG" }, Color(0xFF2E7D78))
        ext in listOf("zip", "rar", "7z", "tar", "gz") || mime.contains("zip") || mime.contains("compressed") ->
            FileVisualInfo(DownloadCategory.ARCHIVES, VectorIcons.TabsGrid, ext.uppercase().ifBlank { "ZIP" }, Color(0xFF5C6B73))
        ext in listOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "txt", "csv", "json") || mime.contains("pdf") || mime.startsWith("text/") ->
            FileVisualInfo(DownloadCategory.DOCS, VectorIcons.BookReader, ext.uppercase().ifBlank { "DOC" }, Color(0xFF3D5A80))
        else ->
            FileVisualInfo(DownloadCategory.ARCHIVES, VectorIcons.DownloadArrow, ext.uppercase().take(4).ifBlank { "FILE" }, primary)
    }
}

@Composable
private fun FileTypeBadgeIcon(
    icon: ImageVector,
    extLabel: String,
    accent: Color
) {
    Column(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.14f))
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Text(
            text = extLabel,
            color = accent,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

private fun formatDownloadSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    return when {
        bytes >= 1_048_576L -> "%.1f MB".format(bytes / 1_048_576.0)
        bytes >= 1024L -> "%d KB".format(bytes / 1024L)
        else -> "$bytes B"
    }
}

@Composable
private fun DownloadsOverlay(
    state: BrowserUiState,
    isStandaloneTab: Boolean = false,
    onBack: () -> Unit,
    onOpenFile: (DownloadEntry) -> Unit,
    onShareFile: (DownloadEntry) -> Unit,
    onCancelDownload: (String) -> Unit,
    onClearDownloads: () -> Unit,
    onRemoveDownload: (String) -> Unit,
    onOpenFolder: () -> Unit,
    onOpenDownloadsTab: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = LocalParrotColors.current
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(DownloadCategory.ALL) }
    var menuExpanded by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<String?>(null) }

    val filtered = remember(state.downloads, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        state.downloads.filter { d ->
            val vis = downloadFileVisual(d.fileName, d.mimeType, colors.primary)
            val catOk = selectedCategory == DownloadCategory.ALL || vis.category == selectedCategory
            val qOk = q.isEmpty() || d.fileName.lowercase().contains(q)
            catOk && qOk
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isStandaloneTab) {
                    SmallSquareIcon(VectorIcons.BackArrow, colors.surfaceMuted, colors.textPrimary, onBack)
                }
                Text(
                    text = "Descargas (${state.downloads.count { !it.removed }})",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Box {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    SmallSquareIcon(VectorIcons.BookmarkStar, colors.surfaceMuted, colors.textPrimary, onOpenFolder)
                    SmallSquareIcon(VectorIcons.SearchLens, colors.surfaceMuted, colors.textPrimary) {
                        showSearch = !showSearch
                        if (!showSearch) searchQuery = ""
                    }
                    SmallSquareIcon(VectorIcons.MoreDots, colors.surfaceMuted, colors.textPrimary) {
                        menuExpanded = true
                    }
                }
                androidx.compose.material3.DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.background(colors.surface)
                ) {
                    if (!isStandaloneTab) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("Abrir página de descargas", color = colors.textPrimary, fontSize = 14.sp) },
                            leadingIcon = { Icon(VectorIcons.DownloadArrow, null, tint = colors.textPrimary, modifier = Modifier.size(18.dp)) },
                            onClick = { menuExpanded = false; onOpenDownloadsTab() }
                        )
                    }
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("Borrar todo el historial de descarga", color = colors.textPrimary, fontSize = 14.sp) },
                        leadingIcon = { Icon(VectorIcons.TrashBin, null, tint = colors.textPrimary, modifier = Modifier.size(18.dp)) },
                        onClick = { menuExpanded = false; onClearDownloads() }
                    )
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("Configuración de Descargas", color = colors.textPrimary, fontSize = 14.sp) },
                        leadingIcon = { Icon(VectorIcons.SettingsSliders, null, tint = colors.textPrimary, modifier = Modifier.size(18.dp)) },
                        onClick = { menuExpanded = false; onOpenSettings() }
                    )
                }
            }
        }

        AnimatedVisibility(visible = showSearch) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceMuted)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = colors.textPrimary, fontSize = 14.sp),
                    decorationBox = { inner ->
                        if (searchQuery.isEmpty()) Text("Buscar descargas...", color = colors.textSecondary, fontSize = 14.sp)
                        inner()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Category Filter Chips (Chrome/Edge style)
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(DownloadCategory.entries) { cat ->
                val active = selectedCategory == cat
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (active) colors.primary else colors.surfaceMuted)
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 13.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = cat.label,
                        color = if (active) colors.onPrimary else colors.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surface)
                            .padding(28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (searchQuery.isNotBlank()) "Sin resultados para \"$searchQuery\"." else "No hay descargas en esta categoría.",
                            color = colors.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { dl ->
                    val isSelected = selectedId == dl.id
                    val vis = downloadFileVisual(dl.fileName, dl.mimeType, colors.primary)
                    val isActive = dl.status == DownloadStatus.DOWNLOADING
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected || isActive) colors.surface else colors.surface.copy(alpha = 0.85f))
                            .clickable {
                                if (isActive) {
                                    selectedId = if (isSelected) null else dl.id
                                } else if (!dl.removed && dl.status == DownloadStatus.COMPLETED) {
                                    onOpenFile(dl)
                                } else {
                                    selectedId = if (isSelected) null else dl.id
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FileTypeBadgeIcon(
                                icon = vis.icon,
                                extLabel = vis.extBadge,
                                accent = vis.color
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = dl.fileName,
                                    color = if (dl.removed) colors.textSecondary else colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textDecoration = if (dl.removed) androidx.compose.ui.text.style.TextDecoration.LineThrough else androidx.compose.ui.text.style.TextDecoration.None
                                )
                                val subtitle = when {
                                    isActive -> listOf(
                                        "${dl.progressPct}%",
                                        dl.speedText,
                                        if (dl.totalBytes > 0L) "${formatDownloadSize(dl.downloadedBytes)} / ${formatDownloadSize(dl.totalBytes)}" else formatDownloadSize(dl.downloadedBytes),
                                        dl.etaText
                                    ).filter { it.isNotBlank() }.joinToString(" · ")
                                    dl.removed -> "Quitado del historial"
                                    dl.status == DownloadStatus.CANCELLED -> "Cancelado"
                                    dl.status == DownloadStatus.FAILED -> "Error en la descarga"
                                    else -> listOf(
                                        "Completado",
                                        formatDownloadSize(dl.totalBytes)
                                    ).filter { it.isNotBlank() }.joinToString(" · ")
                                }
                                Text(
                                    text = subtitle,
                                    color = if (isActive) colors.primary else colors.textSecondary,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (isActive) {
                                    SmallSquareIcon(VectorIcons.CloseIcon, colors.dangerSoft, colors.danger) {
                                        onCancelDownload(dl.id)
                                    }
                                } else {
                                    if (!dl.removed && dl.status == DownloadStatus.COMPLETED) {
                                        SmallSquareIcon(VectorIcons.ShareIcon, colors.surfaceMuted, colors.textPrimary) {
                                            onShareFile(dl)
                                        }
                                    }
                                    SmallSquareIcon(VectorIcons.TrashBin, colors.surfaceMuted, colors.textSecondary) {
                                        onRemoveDownload(dl.id)
                                    }
                                }
                            }
                        }
                        if (isActive) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(colors.surfaceMuted)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((dl.progressPct.coerceIn(2, 100) / 100f))
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(colors.primary)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallSquareIcon(
    icon: ImageVector,
    bg: Color,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
    }
}

private enum class SettingsSection(val title: String) {
    HUB("Configuración"),
    ACCOUNTS("Cuentas y contraseñas"),
    DISCORD("Discord y Escuchar juntos"),
    REMOTE("Control Remoto (PC)"),
    SEARCH("Buscador y compatibilidad"),
    REWARDS("Microsoft Rewards"),
    APPEARANCE("Apariencia y tema"),
    PRIVACY("Privacidad y seguridad"),
    MEDIA("Multimedia y rendimiento"),
    UPDATES("Información y actualizaciones")
}

@Composable
private fun SettingsOverlay(
    state: BrowserUiState,
    viewModel: BrowserViewModel,
    onRequestDefaultBrowser: () -> Unit,
    onBack: () -> Unit,
    onSharePage: () -> Unit,
    onRequestPip: () -> Unit
) {
    val colors = LocalParrotColors.current
    val context = LocalContext.current
    var section by remember { mutableStateOf(SettingsSection.HUB) }
    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            viewModel.setActiveProfileAvatarFromUri(uri)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        ChromeSubScreenHeader(
            title = section.title,
            onBack = {
                if (section != SettingsSection.HUB) {
                    section = SettingsSection.HUB
                } else {
                    onBack()
                }
            }
        )

        AnimatedContent(
            targetState = section,
            transitionSpec = {
                (fadeIn(tween(200)) + slideInVertically(spring(stiffness = Spring.StiffnessMediumLow)) { it / 18 })
                    .togetherWith(fadeOut(tween(140)))
            },
            label = "settingsSubSection"
        ) { activeSection ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (activeSection) {
                    SettingsSection.HUB -> {
                        item {
                            Text(
                                text = "Tú y Parrot",
                                color = colors.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        item {
                            SettingsHubRow(
                                icon = VectorIcons.UserAccount,
                                title = "Cuentas y contraseñas",
                                subtitle = "Google, Microsoft y bóveda local (${state.credentials.size})",
                                onClick = { section = SettingsSection.ACCOUNTS }
                            )
                        }
                        item {
                            SettingsHubRow(
                                icon = VectorIcons.BookmarkStar,
                                title = "Microsoft Rewards",
                                subtitle = if (state.rewardsAutoEnabled) "Automatización activa · ${state.rewardsDelaySeconds}s" else "Búsquedas automáticas y misiones diarias",
                                onClick = { section = SettingsSection.REWARDS }
                            )
                        }
                        item {
                            Text(
                                text = "Configuración básica",
                                color = colors.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp)
                            )
                        }
                        item {
                            SettingsHubRow(
                                icon = VectorIcons.SearchLens,
                                title = "Buscador y compatibilidad",
                                subtitle = "${state.searchEngine.label} · ${state.uaProfile.label} · ${state.textZoom}%",
                                onClick = { section = SettingsSection.SEARCH }
                            )
                        }
                        item {
                            SettingsHubRow(
                                icon = VectorIcons.ParrotMark,
                                title = "Navegador predeterminado",
                                subtitle = if (state.isDefaultBrowser) {
                                    "Parrot ya es tu navegador predeterminado"
                                } else {
                                    "Establecer Parrot como navegador predeterminado"
                                },
                                useAppLogo = true,
                                onClick = onRequestDefaultBrowser
                            )
                        }
                        item {
                            SettingsHubRow(
                                icon = if (state.isDarkTheme) VectorIcons.MoonSoft else VectorIcons.SunSoft,
                                title = "Apariencia y tema",
                                subtitle = "Tema actual: ${state.themeMode.label}",
                                onClick = { section = SettingsSection.APPEARANCE }
                            )
                        }
                        item {
                            Text(
                                text = "Avanzada",
                                color = colors.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp)
                            )
                        }
                        item {
                            SettingsHubRow(
                                icon = VectorIcons.LockShield,
                                title = "Privacidad y seguridad",
                                subtitle = "Cookies, Do Not Track, respaldo y limpiar datos",
                                onClick = { section = SettingsSection.PRIVACY }
                            )
                        }
                        item {
                            SettingsHubRow(
                                icon = VectorIcons.Headphones,
                                title = "Discord y Escuchar juntos",
                                subtitle = if (state.listenRoomCode.isNotBlank()) "Sala activa: ${state.listenRoomCode}" else if (state.discordActivityEnabled) "Actividad musical activa · Toca para conectar" else "Comparte lo que escuchas y crea salas simultáneas",
                                onClick = { section = SettingsSection.DISCORD }
                            )
                        }
                        item {
                            SettingsHubRow(
                                icon = VectorIcons.DesktopMonitor,
                                title = "Control Remoto (PC)",
                                subtitle = if (state.connectedRemoteDevice != null) "Conectado a ${state.connectedRemoteDevice.deviceName}" else if (state.remoteControlEnabled) "Activado · Toca para buscar tu PC" else "Controla la música de Parrot Desktop desde aquí",
                                onClick = {
                                    section = SettingsSection.REMOTE
                                    if (state.remoteControlEnabled) viewModel.scanRemoteDesktopDevices()
                                }
                            )
                        }
                        item {
                            SettingsHubRow(
                                icon = VectorIcons.Headphones,
                                title = "Multimedia y rendimiento",
                                subtitle = "Segundo plano, Mini Ventana PiP, YouTube 60 FPS y AdBlock",
                                onClick = { section = SettingsSection.MEDIA }
                            )
                        }
                        item {
                            SettingsHubRow(
                                icon = VectorIcons.DownloadArrow,
                                title = "Información y actualizaciones",
                                subtitle = if (state.availableUpdate != null) "Nueva versión v${state.availableUpdate.version} disponible" else "Versión v${viewModel.currentAppVersionName()}",
                                onClick = { section = SettingsSection.UPDATES }
                            )
                        }
                    }

                    SettingsSection.ACCOUNTS -> {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surface)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Cuentas y Sincronización", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                AccountRow(
                                    label = "Cuenta de Google",
                                    signedIn = state.accountStatus.googleSignedIn,
                                    onAction = { viewModel.navigateActiveTab("https://accounts.google.com") }
                                )
                                AccountRow(
                                    label = "Cuenta de Microsoft (Bing / Rewards)",
                                    signedIn = state.accountStatus.microsoftSignedIn,
                                    onAction = { viewModel.navigateActiveTab("https://rewards.bing.com") }
                                )
                                FlatButton(
                                    modifier = Modifier.fillMaxWidth(),
                                    text = "Abrir Gestor de contraseñas (${state.credentials.size})",
                                    icon = VectorIcons.LockShield,
                                    bg = colors.primarySoft,
                                    fg = colors.primary,
                                    onClick = { viewModel.setOverlay(BrowserOverlay.PASSWORDS) }
                                )
                            }
                        }
                        item {
                            val csvImp = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
                                if (u != null) viewModel.importPasswordsFromCsvUri(u)
                            }
                            val cookiesImp = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
                                if (u != null) viewModel.importSessionCookiesFromUri(u)
                            }
                            val cookiesExp = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
                                if (u != null) viewModel.exportSessionCookiesToUri(u)
                            }
                            val backupExp = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
                                if (u != null) viewModel.exportFullBackupToUri(u)
                            }
                            val backupImp = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
                                if (u != null) viewModel.importFullBackupFromUri(u)
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surface)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Importar y exportar datos", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Compatible con Parrot Desktop, Chrome, Edge, Firefox, Opera y Opera GX.",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp
                                )
                                FlatButton(
                                    modifier = Modifier.fillMaxWidth(),
                                    text = "Importar contraseñas (.csv)",
                                    icon = VectorIcons.LockShield,
                                    bg = colors.primarySoft,
                                    fg = colors.primary,
                                    onClick = { csvImp.launch(arrayOf("text/*", "text/csv", "*/*")) }
                                )
                                FlatButton(
                                    modifier = Modifier.fillMaxWidth(),
                                    text = "Importar cookies / sesión (.json / .txt)",
                                    icon = VectorIcons.DownloadArrow,
                                    bg = colors.surfaceMuted,
                                    fg = colors.textPrimary,
                                    onClick = { cookiesImp.launch(arrayOf("application/json", "text/*", "*/*")) }
                                )
                                FlatButton(
                                    modifier = Modifier.fillMaxWidth(),
                                    text = "Exportar sesión y cookies (.json)",
                                    icon = VectorIcons.ShareIcon,
                                    bg = colors.surfaceMuted,
                                    fg = colors.textPrimary,
                                    onClick = { cookiesExp.launch("Parrot-Session-Cookies.json") }
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    FlatButton(
                                        modifier = Modifier.weight(1f),
                                        text = "Exportar respaldo",
                                        icon = VectorIcons.BookmarkStar,
                                        bg = colors.surfaceMuted,
                                        fg = colors.textPrimary,
                                        onClick = { backupExp.launch("Parrot-Android-Backup.json") }
                                    )
                                    FlatButton(
                                        modifier = Modifier.weight(1f),
                                        text = "Restaurar",
                                        icon = VectorIcons.ReloadIcon,
                                        bg = colors.surfaceMuted,
                                        fg = colors.textPrimary,
                                        onClick = { backupImp.launch(arrayOf("application/json", "*/*")) }
                                    )
                                }
                            }
                        }
                        item {
                            var newProfName by remember { mutableStateOf("") }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surface)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Perfiles de Parrot", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(colors.surfaceMuted)
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        BasicTextField(
                                            value = newProfName,
                                            onValueChange = { newProfName = it },
                                            singleLine = true,
                                            textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.5.sp),
                                            cursorBrush = SolidColor(colors.primary),
                                            decorationBox = { inner ->
                                                if (newProfName.isEmpty()) Text("Nuevo perfil (ej. Trabajo)", color = colors.textSecondary, fontSize = 13.5.sp)
                                                inner()
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    FlatButton(
                                        text = "Crear",
                                        icon = VectorIcons.PlusIcon,
                                        bg = colors.primary,
                                        fg = colors.onPrimary,
                                        onClick = {
                                            if (newProfName.isNotBlank()) {
                                                viewModel.createProfile(newProfName)
                                                newProfName = ""
                                            }
                                        }
                                    )
                                }
                                state.profiles.forEach { prof ->
                                    val isActive = prof.id == state.activeProfileId
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isActive) colors.primarySoft else colors.surfaceMuted)
                                            .clickable { viewModel.switchProfile(prof.id) }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ProfileAvatarCircle(profile = prof, sizeDp = 36)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isActive) "${prof.name} (Activo)" else prof.name,
                                                color = colors.textPrimary,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = when {
                                                    prof.avatarDataUrl.isNotBlank() -> "Foto personalizada · ${prof.email.ifBlank { if (prof.syncEnabled) "Sincronizado" else "Perfil local" }}"
                                                    prof.googleAvatarUrl.isNotBlank() -> "Foto de Google · ${prof.email.ifBlank { "Cuenta Google" }}"
                                                    prof.email.isNotBlank() -> prof.email
                                                    prof.syncEnabled -> "Sincronizado"
                                                    else -> "Perfil local"
                                                },
                                                color = colors.textSecondary,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (isActive) {
                                            FlatButton(
                                                text = "Foto",
                                                icon = VectorIcons.UserAccount,
                                                bg = colors.surface,
                                                fg = colors.primary,
                                                onClick = { avatarPickerLauncher.launch("image/*") }
                                            )
                                        }
                                        if (state.profiles.size > 1) {
                                            SmallSquareIcon(VectorIcons.TrashBin, colors.dangerSoft, colors.danger) {
                                                viewModel.deleteProfile(prof.id)
                                            }
                                        }
                                    }
                                }
                                val activeProfForPhoto = state.profiles.firstOrNull { it.id == state.activeProfileId }
                                if (activeProfForPhoto != null) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        FlatButton(
                                            modifier = Modifier.weight(1f),
                                            text = "Cambiar foto de perfil",
                                            icon = VectorIcons.UserAccount,
                                            bg = colors.primarySoft,
                                            fg = colors.primary,
                                            onClick = { avatarPickerLauncher.launch("image/*") }
                                        )
                                        if (activeProfForPhoto.avatarDataUrl.isNotBlank()) {
                                            FlatButton(
                                                text = "Quitar",
                                                icon = VectorIcons.TrashBin,
                                                bg = colors.dangerSoft,
                                                fg = colors.danger,
                                                onClick = { viewModel.clearActiveProfileCustomAvatar() }
                                            )
                                        }
                                    }
                                }
                                ToggleRow(
                                    title = "Continuar donde lo dejaste al abrir",
                                    checked = state.startupMode == "continue",
                                    onCheckedChange = { enabled ->
                                        viewModel.setStartupMode(if (enabled) "continue" else "new_tab")
                                    }
                                )
                            }
                        }
                    }

                    SettingsSection.DISCORD -> {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(colors.surface)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    "Conectar Parrot con Discord",
                                    color = colors.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                ToggleRow(
                                    title = "Compartir actividad musical (Escuchando...)",
                                    checked = state.discordActivityEnabled,
                                    onCheckedChange = viewModel::setDiscordActivityEnabled
                                )
                                Text(
                                    text = "Detecta automáticamente YouTube, YouTube Music, Spotify, Deezer, Claro Música, Claro Video, SoundCloud, Apple Music, Tidal y Twitch.",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FlatButton(
                                        modifier = Modifier.weight(1f),
                                        text = "Conectar vía PC (Rich Presence)",
                                        icon = VectorIcons.DesktopMonitor,
                                        bg = Color(0xFF5865F2),
                                        fg = Color.White,
                                        onClick = {
                                            section = SettingsSection.REMOTE
                                            if (state.remoteControlEnabled) viewModel.scanRemoteDesktopDevices()
                                        }
                                    )
                                }
                                var webhookInput by remember(state.discordWebhookUrl) { mutableStateOf(state.discordWebhookUrl) }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.surfaceMuted)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Webhook de Discord (opcional)", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Pega un Webhook de tu servidor de Discord para publicar automáticamente cada canción que escuches desde Android.",
                                        color = colors.textSecondary,
                                        fontSize = 11.5.sp
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.surface)
                                            .padding(horizontal = 10.dp, vertical = 9.dp)
                                    ) {
                                        if (webhookInput.isEmpty()) {
                                            Text("https://discord.com/api/webhooks/...", color = colors.textSecondary, fontSize = 12.sp)
                                        }
                                        BasicTextField(
                                            value = webhookInput,
                                            onValueChange = { webhookInput = it },
                                            singleLine = true,
                                            textStyle = TextStyle(color = colors.textPrimary, fontSize = 12.sp),
                                            cursorBrush = SolidColor(colors.primary),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    FlatButton(
                                        text = "Guardar Webhook de Discord",
                                        icon = VectorIcons.CheckMark,
                                        bg = colors.primarySoft,
                                        fg = colors.primary,
                                        onClick = { viewModel.setDiscordWebhookUrl(webhookInput) }
                                    )
                                }
                                var listenCodeInput by remember { mutableStateOf("") }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.surfaceMuted)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Escuchar juntos en vivo (Sincronización simultánea)", color = colors.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        state.listenRoomStatus.ifBlank { "Crea una sala o solicita unirte para escuchar la misma canción simultáneamente con amigos en Parrot Windows o Android." },
                                        color = colors.textSecondary,
                                        fontSize = 11.5.sp
                                    )
                                    if (state.listenRoomCode.isNotBlank()) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FlatButton(
                                                text = "${state.listenRoomCode} · Copiar",
                                                icon = VectorIcons.ShareIcon,
                                                bg = colors.primarySoft,
                                                fg = colors.primary,
                                                onClick = {
                                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cb?.setPrimaryClip(ClipData.newPlainText("Sala Parrot", state.listenRoomCode))
                                                }
                                            )
                                            FlatButton(
                                                text = "Salir",
                                                icon = VectorIcons.CloseIcon,
                                                bg = colors.surface,
                                                fg = colors.textPrimary,
                                                onClick = viewModel::leaveListenRoom
                                            )
                                        }
                                    } else {
                                        FlatButton(
                                            text = "Crear sala Escuchar juntos",
                                            icon = VectorIcons.PlayTriangle,
                                            bg = colors.primary,
                                            fg = Color.White,
                                            onClick = viewModel::createListenRoom
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(colors.surface)
                                                    .padding(horizontal = 10.dp, vertical = 9.dp)
                                            ) {
                                                if (listenCodeInput.isEmpty()) {
                                                    Text("Código (ej. PARROT-4821)", color = colors.textSecondary, fontSize = 12.sp)
                                                }
                                                BasicTextField(
                                                    value = listenCodeInput,
                                                    onValueChange = { listenCodeInput = it },
                                                    singleLine = true,
                                                    textStyle = TextStyle(color = colors.textPrimary, fontSize = 12.5.sp),
                                                    cursorBrush = SolidColor(colors.primary),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            FlatButton(
                                                text = "Solicitar",
                                                icon = VectorIcons.SearchLens,
                                                bg = colors.primarySoft,
                                                fg = colors.primary,
                                                onClick = { viewModel.joinListenRoom(listenCodeInput) }
                                            )
                                        }
                                    }
                                    state.listenJoinRequests.forEach { rq ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.surface)
                                                .padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text("${rq.from} quiere escuchar contigo", color = colors.textPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(colors.primary)
                                                    .clickable { viewModel.respondListenJoinRequest(rq.id, true) }
                                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                            ) {
                                                Text("Aceptar", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(colors.surfaceMuted)
                                                    .clickable { viewModel.respondListenJoinRequest(rq.id, false) }
                                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                            ) {
                                                Text("No", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SettingsSection.REMOTE -> {
                        item {
                            var accDraft by remember(state.remoteAccount) { mutableStateOf(state.remoteAccount) }
                            var manualIp by remember { mutableStateOf("") }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surface)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Control Remoto de Parrot Desktop", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Controla la música, búsquedas y reproducción de tu laptop en la misma red Wi-Fi. Cada usuario enlaza su propia cuenta para evitar cruces.",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp
                                )
                                ToggleRow(
                                    title = "Activar Control Remoto",
                                    checked = state.remoteControlEnabled,
                                    onCheckedChange = viewModel::setRemoteControlEnabled
                                )
                                val remoteProf = state.profiles.firstOrNull { it.id == state.activeProfileId } ?: state.profiles.firstOrNull()
                                if (remoteProf != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colors.surfaceMuted)
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ProfileAvatarCircle(profile = remoteProf, sizeDp = 42)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = remoteProf.name,
                                                color = colors.textPrimary,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Se mostrará en el notch de Parrot Desktop al conectar",
                                                color = colors.textSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 2
                                            )
                                        }
                                        FlatButton(
                                            text = "Foto",
                                            icon = VectorIcons.UserAccount,
                                            bg = colors.primarySoft,
                                            fg = colors.primary,
                                            onClick = { avatarPickerLauncher.launch("image/*") }
                                        )
                                    }
                                }
                                if (state.remoteControlEnabled) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(colors.surfaceMuted)
                                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            BasicTextField(
                                                value = accDraft,
                                                onValueChange = { accDraft = it },
                                                singleLine = true,
                                                textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.5.sp),
                                                cursorBrush = SolidColor(colors.primary),
                                                decorationBox = { inner ->
                                                    if (accDraft.isEmpty()) Text("Tu cuenta (ej. pepito@gmail.com)", color = colors.textSecondary, fontSize = 13.sp)
                                                    inner()
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                        FlatButton(
                                            text = "Guardar",
                                            icon = VectorIcons.CheckMark,
                                            bg = colors.primary,
                                            fg = colors.onPrimary,
                                            onClick = { viewModel.setRemoteAccount(accDraft) }
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        FlatButton(
                                            modifier = Modifier.weight(1f),
                                            text = if (state.remoteScanning) "Buscando PCs..." else "Buscar PCs en red",
                                            icon = VectorIcons.ReloadIcon,
                                            bg = colors.primarySoft,
                                            fg = colors.primary,
                                            onClick = { viewModel.scanRemoteDesktopDevices() }
                                        )
                                        if (state.connectedRemoteDevice != null) {
                                            FlatButton(
                                                text = "Abrir control",
                                                icon = VectorIcons.DesktopMonitor,
                                                bg = colors.primary,
                                                fg = colors.onPrimary,
                                                onClick = { viewModel.setOverlay(BrowserOverlay.REMOTE) }
                                            )
                                        }
                                    }
                                    val myAcc = state.remoteAccount.trim().lowercase()
                                    if (state.remoteDevices.isEmpty()) {
                                        Text(
                                            "No se detectaron PCs todavía. Abre Parrot Desktop en tu computadora en la misma red Wi-Fi.",
                                            color = colors.textSecondary,
                                            fontSize = 12.sp
                                        )
                                    } else {
                                        state.remoteDevices.forEach { dev ->
                                            val isMine = myAcc.isNotEmpty() && dev.account.trim().lowercase() == myAcc
                                            val isConnected = state.connectedRemoteDevice?.deviceId == dev.deviceId
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(if (isMine || isConnected) colors.primarySoft else colors.surfaceMuted)
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(VectorIcons.DesktopMonitor, null, tint = if (isMine || isConnected) colors.primary else colors.textSecondary, modifier = Modifier.size(22.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(dev.deviceName, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(
                                                        text = when {
                                                            isConnected -> "Conectado · ${dev.ip}"
                                                            isMine -> "Tu cuenta (${dev.account}) · Enlace automático"
                                                            dev.account.isNotBlank() -> "Cuenta: ${dev.account} · Requiere PIN"
                                                            else -> "${dev.ip} · Requiere PIN"
                                                        },
                                                        color = if (isMine || isConnected) colors.primary else colors.textSecondary,
                                                        fontSize = 11.5.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                FlatButton(
                                                    text = if (isConnected) "Abrir" else "Conectar",
                                                    icon = VectorIcons.CheckMark,
                                                    bg = if (isMine || isConnected) colors.primary else colors.surface,
                                                    fg = if (isMine || isConnected) colors.onPrimary else colors.textPrimary,
                                                    onClick = { viewModel.connectRemoteDevice(dev) }
                                                )
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(colors.surfaceMuted)
                                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            BasicTextField(
                                                value = manualIp,
                                                onValueChange = { manualIp = it },
                                                singleLine = true,
                                                textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.sp),
                                                cursorBrush = SolidColor(colors.primary),
                                                decorationBox = { inner ->
                                                    if (manualIp.isEmpty()) Text("Conectar por IP manual (ej. 192.168.1.15)", color = colors.textSecondary, fontSize = 12.sp)
                                                    inner()
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                        FlatButton(
                                            text = "Ir",
                                            icon = VectorIcons.ForwardArrow,
                                            bg = colors.surfaceMuted,
                                            fg = colors.textPrimary,
                                            onClick = { viewModel.connectRemoteManualIp(manualIp) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    SettingsSection.SEARCH -> {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surface)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                SettingsDropdownRow(
                                    title = "Buscador predeterminado",
                                    selectedLabel = state.searchEngine.label,
                                    options = SearchEngine.entries.map { it to it.label },
                                    selectedOption = state.searchEngine,
                                    onSelect = viewModel::setSearchEngine
                                )
                                SettingsDropdownRow(
                                    title = "Perfil de navegador (Bing / Rewards)",
                                    selectedLabel = state.uaProfile.label,
                                    options = UserAgentProfile.entries.map { it to it.label },
                                    selectedOption = state.uaProfile,
                                    onSelect = viewModel::setUserAgentProfile
                                )
                                SettingsDropdownRow(
                                    title = "Zoom de texto",
                                    selectedLabel = "${state.textZoom}%",
                                    options = listOf(85, 100, 115, 130, 150).map { it to "$it%" },
                                    selectedOption = state.textZoom,
                                    onSelect = viewModel::setTextZoom
                                )
                            }
                        }
                    }

                    SettingsSection.REWARDS -> {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surface)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ToggleRow(
                                    title = "Activar automatización de Rewards",
                                    checked = state.rewardsAutoEnabled,
                                    onCheckedChange = viewModel::setRewardsAutoEnabled
                                )
                                ToggleRow(
                                    title = "Notificación diaria de nuevas misiones",
                                    checked = state.rewardsDailyNotifEnabled,
                                    onCheckedChange = viewModel::setRewardsDailyNotifEnabled
                                )
                                SettingsDropdownRow(
                                    title = "Búsquedas móviles (Edge Móvil)",
                                    selectedLabel = "${state.rewardsMobileSearches} búsquedas",
                                    options = listOf(0, 10, 20, 30).map { it to "$it búsquedas" },
                                    selectedOption = state.rewardsMobileSearches,
                                    onSelect = viewModel::setRewardsMobileSearches
                                )
                                SettingsDropdownRow(
                                    title = "Búsquedas PC (Edge Escritorio)",
                                    selectedLabel = "${state.rewardsDesktopSearches} búsquedas",
                                    options = listOf(0, 10, 20, 30).map { it to "$it búsquedas" },
                                    selectedOption = state.rewardsDesktopSearches,
                                    onSelect = viewModel::setRewardsDesktopSearches
                                )
                                SettingsDropdownRow(
                                    title = "Pausa entre cada búsqueda",
                                    selectedLabel = "${state.rewardsDelaySeconds} segundos",
                                    options = listOf(4, 6, 8, 12, 15).map { it to "$it segundos" },
                                    selectedOption = state.rewardsDelaySeconds,
                                    onSelect = viewModel::setRewardsDelaySeconds
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FlatButton(
                                        modifier = Modifier.weight(1f),
                                        text = if (state.rewardsRunningProgress != null) "Detener" else "Iniciar búsquedas",
                                        icon = if (state.rewardsRunningProgress != null) VectorIcons.CloseIcon else VectorIcons.SearchLens,
                                        bg = if (state.rewardsRunningProgress != null) colors.dangerSoft else colors.primarySoft,
                                        fg = if (state.rewardsRunningProgress != null) colors.danger else colors.primary,
                                        onClick = {
                                            if (state.rewardsRunningProgress != null) {
                                                viewModel.stopRewardsAutoSearch()
                                            } else {
                                                viewModel.startRewardsAutoSearch()
                                            }
                                        }
                                    )
                                    FlatButton(
                                        modifier = Modifier.weight(1f),
                                        text = "Reclamar tareas",
                                        icon = VectorIcons.CheckMark,
                                        bg = colors.secondarySoft,
                                        fg = colors.secondary,
                                        onClick = { viewModel.claimRewardsTasksNow() }
                                    )
                                }
                            }
                        }
                    }

                    SettingsSection.APPEARANCE -> {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surface)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Tema de Parrot", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text("Color de la barra superior (compatible con temas Chrome/Edge)", color = colors.textSecondary, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    listOf(
                                        Triple("default", 0L, Color(0xFF2B2D31)),
                                        Triple("ocean", 0xFF0F2636L, Color(0xFF153448)),
                                        Triple("forest", 0xFF0F2820L, Color(0xFF16382C)),
                                        Triple("midnight", 0xFF10121CL, Color(0xFF171A26)),
                                        Triple("slate", 0xFFCFD8E3L, Color(0xFFDCE3EB)),
                                        Triple("rose", 0xFF2C1318L, Color(0xFF3B1C22))
                                    ).forEach { (tid, hex, swatch) ->
                                        val isCur = state.homeThemeId == tid
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(17.dp))
                                                .background(swatch)
                                                .clickable { viewModel.setHomeTheme(tid, hex) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isCur) {
                                                Icon(VectorIcons.CheckMark, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                                ThemeMode.entries.forEach { mode ->
                                    val selected = state.themeMode == mode
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) colors.primarySoft else colors.surfaceMuted)
                                            .clickable { viewModel.setThemeMode(mode) }
                                            .padding(horizontal = 14.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = mode.label,
                                            color = if (selected) colors.primary else colors.textPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                        if (selected) {
                                            Icon(
                                                imageVector = VectorIcons.CheckMark,
                                                contentDescription = null,
                                                tint = colors.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                ToggleRow(
                                    title = "Mostrar icono de AdDock en la barra",
                                    checked = state.showDefaultExtIcon,
                                    onCheckedChange = viewModel::setShowDefaultExtIcon
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Diseño de pantalla principal y menú", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                listOf("chrome" to "Estilo Google Chrome", "edge" to "Estilo Microsoft Edge").forEach { (key, label) ->
                                    val selected = state.homeStyle == key
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) colors.primarySoft else colors.surfaceMuted)
                                            .clickable { viewModel.setHomeStyle(key) }
                                            .padding(horizontal = 14.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (selected) colors.primary else colors.textPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                        if (selected) {
                                            Icon(
                                                imageVector = VectorIcons.CheckMark,
                                                contentDescription = null,
                                                tint = colors.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SettingsSection.PRIVACY -> {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surface)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ToggleRow(
                                    title = "Bloquear cookies de terceros",
                                    checked = state.blockThirdPartyCookies,
                                    onCheckedChange = viewModel::setBlockThirdPartyCookies
                                )
                                ToggleRow(
                                    title = "Enviar señal Do Not Track (DNT)",
                                    checked = state.doNotTrack,
                                    onCheckedChange = viewModel::setDoNotTrack
                                )
                                FlatButton(
                                    modifier = Modifier.fillMaxWidth(),
                                    text = "Copiar respaldo JSON",
                                    icon = VectorIcons.BookmarkStar,
                                    bg = colors.primarySoft,
                                    fg = colors.primary,
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("backup", viewModel.exportBackupJson()))
                                    }
                                )
                            }
                        }
                        item {
                            var clrHistory by remember { mutableStateOf(true) }
                            var clrCookies by remember { mutableStateOf(false) }
                            var clrCache by remember { mutableStateOf(true) }
                            var clrDownloads by remember { mutableStateOf(false) }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surface)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Borrar datos de navegación", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                ToggleRow(title = "Historial de navegación", checked = clrHistory, onCheckedChange = { clrHistory = it })
                                ToggleRow(title = "Cookies y sesiones de sitios", checked = clrCookies, onCheckedChange = { clrCookies = it })
                                ToggleRow(title = "Caché e imágenes temporales", checked = clrCache, onCheckedChange = { clrCache = it })
                                ToggleRow(title = "Historial de descargas", checked = clrDownloads, onCheckedChange = { clrDownloads = it })
                                FlatButton(
                                    modifier = Modifier.fillMaxWidth(),
                                    text = "Borrar datos seleccionados",
                                    icon = VectorIcons.TrashBin,
                                    bg = colors.dangerSoft,
                                    fg = colors.danger,
                                    onClick = {
                                        viewModel.clearBrowsingDataGranular(clrHistory, clrCookies, clrCache, clrDownloads)
                                    }
                                )
                            }
                        }
                    }

                    SettingsSection.MEDIA -> {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surface)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ToggleRow(
                                    title = "Escuchar en segundo plano (todas las webs)",
                                    checked = state.backgroundPlaybackEnabled,
                                    onCheckedChange = viewModel::setBackgroundPlaybackEnabled
                                )
                                ToggleRow(
                                    title = "Mini ventana automática al salir (PiP)",
                                    checked = state.autoPipOnLeave,
                                    onCheckedChange = viewModel::setAutoPipOnLeave
                                )
                                ToggleRow(
                                    title = "Compartir actividad con Discord (Escuchando...)",
                                    checked = state.discordActivityEnabled,
                                    onCheckedChange = viewModel::setDiscordActivityEnabled
                                )
                                Text(
                                    text = "Compatible con YouTube, YouTube Music, Spotify, Deezer, Claro Música, Claro Video, SoundCloud y más.",
                                    color = colors.textSecondary,
                                    fontSize = 11.5.sp
                                )
                                var listenCodeInput by remember { mutableStateOf("") }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.surfaceMuted)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Escuchar juntos en vivo", color = colors.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        state.listenRoomStatus.ifBlank { "Crea una sala o solicita unirte para escuchar la misma canción simultáneamente con amigos en Parrot." },
                                        color = colors.textSecondary,
                                        fontSize = 11.5.sp
                                    )
                                    if (state.listenRoomCode.isNotBlank()) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FlatButton(
                                                text = "${state.listenRoomCode} · Copiar",
                                                icon = VectorIcons.ShareIcon,
                                                bg = colors.primarySoft,
                                                fg = colors.primary,
                                                onClick = {
                                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cb?.setPrimaryClip(ClipData.newPlainText("Sala Parrot", state.listenRoomCode))
                                                }
                                            )
                                            FlatButton(
                                                text = "Salir",
                                                icon = VectorIcons.CloseIcon,
                                                bg = colors.surface,
                                                fg = colors.textPrimary,
                                                onClick = viewModel::leaveListenRoom
                                            )
                                        }
                                    } else {
                                        FlatButton(
                                            text = "Crear sala Escuchar juntos",
                                            icon = VectorIcons.PlayTriangle,
                                            bg = colors.primary,
                                            fg = Color.White,
                                            onClick = viewModel::createListenRoom
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(colors.surface)
                                                    .padding(horizontal = 10.dp, vertical = 9.dp)
                                            ) {
                                                if (listenCodeInput.isEmpty()) {
                                                    Text("Código (ej. PARROT-4821)", color = colors.textSecondary, fontSize = 12.sp)
                                                }
                                                BasicTextField(
                                                    value = listenCodeInput,
                                                    onValueChange = { listenCodeInput = it },
                                                    singleLine = true,
                                                    textStyle = TextStyle(color = colors.textPrimary, fontSize = 12.5.sp),
                                                    cursorBrush = SolidColor(colors.primary),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            FlatButton(
                                                text = "Solicitar",
                                                icon = VectorIcons.SearchLens,
                                                bg = colors.primarySoft,
                                                fg = colors.primary,
                                                onClick = { viewModel.joinListenRoom(listenCodeInput) }
                                            )
                                        }
                                    }
                                    state.listenJoinRequests.forEach { rq ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.surface)
                                                .padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text("${rq.from} quiere escuchar contigo", color = colors.textPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(colors.primary)
                                                    .clickable { viewModel.respondListenJoinRequest(rq.id, true) }
                                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                            ) {
                                                Text("Aceptar", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(colors.surfaceMuted)
                                                    .clickable { viewModel.respondListenJoinRequest(rq.id, false) }
                                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                            ) {
                                                Text("No", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                                ToggleRow(
                                    title = "Aceleración por hardware (60 FPS YouTube)",
                                    checked = state.youtubeHwAccel,
                                    onCheckedChange = viewModel::setYoutubeHwAccel
                                )
                                ToggleRow(
                                    title = "Bloqueador de rastreadores en Rust",
                                    checked = state.adblockEnabled,
                                    onCheckedChange = viewModel::setAdblockEnabled
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FlatButton(
                                        modifier = Modifier.weight(1f),
                                        text = "Mini Ventana",
                                        icon = VectorIcons.PipWindow,
                                        bg = colors.primarySoft,
                                        fg = colors.primary,
                                        onClick = {
                                            viewModel.setOverlay(BrowserOverlay.NONE)
                                            onRequestPip()
                                        }
                                    )
                                    FlatButton(
                                        modifier = Modifier.weight(1f),
                                        text = "Compartir",
                                        icon = VectorIcons.ShareIcon,
                                        bg = colors.surfaceMuted,
                                        fg = colors.textPrimary,
                                        onClick = onSharePage
                                    )
                                }
                            }
                        }
                    }

                    SettingsSection.UPDATES -> {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surface)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Parrot Navegador",
                                    color = colors.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Versión instalada: v${viewModel.currentAppVersionName()}",
                                    color = colors.textSecondary,
                                    fontSize = 13.sp
                                )
                                FlatButton(
                                    modifier = Modifier.fillMaxWidth(),
                                    text = "Buscar actualizaciones",
                                    icon = VectorIcons.ReloadIcon,
                                    bg = colors.surfaceMuted,
                                    fg = colors.textPrimary,
                                    onClick = { viewModel.checkForUpdates(manual = true) }
                                )
                                val upd = state.availableUpdate
                                if (upd != null) {
                                    FlatButton(
                                        modifier = Modifier.fillMaxWidth(),
                                        text = "Instalar v${upd.version}",
                                        icon = VectorIcons.DownloadArrow,
                                        bg = colors.primarySoft,
                                        fg = colors.primary,
                                        onClick = { viewModel.downloadAndInstallUpdate() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YouTubeDownloadSheet(
    state: BrowserUiState,
    onSelectOption: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalParrotColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomEnd
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.surface,
            tonalElevation = 0.dp,
            shadowElevation = 14.dp,
            modifier = Modifier
                .padding(end = 14.dp, bottom = 148.dp)
                .widthIn(min = 240.dp, max = 304.dp)
                .heightIn(max = 360.dp)
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Descargar música o video",
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = state.ytDownloadTitle.ifBlank { "YouTube" },
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                SmallSquareIcon(VectorIcons.CloseIcon, colors.surfaceMuted, colors.textPrimary, onDismiss)
            }

            if (state.ytDownloadLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Analizando calidades disponibles...",
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                }
            } else if (state.ytDownloadError != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.dangerSoft)
                        .padding(16.dp)
                ) {
                    Text(
                        text = state.ytDownloadError,
                        color = colors.danger,
                        fontSize = 13.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        Text(
                            text = "Música y Audio",
                            color = Color(0xFF288E56),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                    items(state.ytAudioOptions, key = { "a_${it.first}" }) { (id, label) ->
                        val hint = when (id) {
                            "audio_min" -> "Menor calidad y peso mínimo · ideal si tienes poco espacio."
                            "audio_128" -> "Equilibrado · buena calidad diaria sin ocupar mucho."
                            "audio_320" -> "Alta calidad · sonido muy nítido recomendado para audífonos."
                            "audio_opus" -> "Óptimo nativo · mejor relación calidad/peso directa de YouTube."
                            "audio_flac" -> "Máxima fidelidad sin pérdida · archivo grande."
                            "audio_wav" -> "Sin compresión (estudio) · máxima calidad, archivo más pesado."
                            else -> "Formato de audio compatible."
                        }
                        DownloadQualityOptionRow(
                            title = label,
                            subtitle = hint,
                            accent = Color(0xFF288E56),
                            onClick = { onSelectOption(id) }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Video (MP4)",
                            color = colors.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                    items(state.ytVideoOptions, key = { "v_${it.first}" }) { (id, label) ->
                        val h = id.removePrefix("video_").toIntOrNull()
                        val hint = when {
                            id == "video_min" || (h != null && h <= 360) ->
                                "Menor calidad · archivo ligero para ahorrar datos."
                            h != null && h <= 720 ->
                                "Calidad equilibrada HD · buena imagen con tamaño moderado."
                            else ->
                                "Mejor calidad / máxima nitidez · archivo más pesado."
                        }
                        DownloadQualityOptionRow(
                            title = label,
                            subtitle = hint,
                            accent = colors.primary,
                            onClick = { onSelectOption(id) }
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun DownloadQualityOptionRow(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalParrotColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = VectorIcons.DownloadArrow,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun SettingsHubRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    useAppLogo: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalParrotColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceMuted),
            contentAlignment = Alignment.Center
        ) {
            if (useAppLogo) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_parrot),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(colors.primary),
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = VectorIcons.ForwardArrow,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun <T> SettingsDropdownRow(
    title: String,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    selectedOption: T,
    onSelect: (T) -> Unit
) {
    val colors = LocalParrotColors.current
    var expanded by remember { mutableStateOf(false) }

    Column {
        Text(text = title, color = colors.textSecondary, fontSize = 12.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceMuted)
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = selectedLabel, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Icon(
                    imageVector = VectorIcons.ChevronDown,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = colors.surface
            ) {
                options.forEach { (opt, label) ->
                    val isSelected = opt == selectedOption
                    DropdownMenuItem(
                        text = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSelected) colors.primary else colors.textPrimary,
                                    fontSize = 13.sp
                                )
                                if (isSelected) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = VectorIcons.CheckMark,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        },
                        onClick = {
                            expanded = false
                            onSelect(opt)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountRow(
    label: String,
    signedIn: Boolean,
    onAction: () -> Unit
) {
    val colors = LocalParrotColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceMuted)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(
                text = if (signedIn) "Sesión activa" else "Sin sesión iniciada",
                color = if (signedIn) colors.primary else colors.textSecondary,
                fontSize = 11.sp
            )
        }
        FlatButton(
            text = if (signedIn) "Abrir" else "Iniciar sesión",
            icon = VectorIcons.UserAccount,
            bg = colors.surface,
            fg = colors.primary,
            onClick = onAction
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalParrotColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceMuted)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onPrimary,
                checkedTrackColor = colors.primary,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.surface,
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun FlatButton(
    modifier: Modifier = Modifier,
    text: String,
    icon: ImageVector,
    bg: Color,
    fg: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = text,
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}


private fun formatRemoteTime(sec: Double): String {
    val total = sec.toInt().coerceAtLeast(0)
    val mins = total / 60
    val rem = total % 60
    return "%d:%02d".format(mins, rem)
}

@Composable
private fun ProfileAvatarCircle(profile: UserProfile, sizeDp: Int = 36) {
    val customBitmap = remember(profile.avatarDataUrl) {
        if (profile.avatarDataUrl.startsWith("data:image")) {
            runCatching {
                val b64 = profile.avatarDataUrl.substringAfter("base64,")
                val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        } else null
    }
    var remoteBitmap by remember(profile.googleAvatarUrl) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(profile.googleAvatarUrl, customBitmap) {
        if (customBitmap == null && profile.googleAvatarUrl.startsWith("http")) {
            val bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                ParrotRemoteClient.downloadThumbnail(profile.googleAvatarUrl)
            }
            if (bmp != null) remoteBitmap = bmp.asImageBitmap()
        }
    }
    val img = customBitmap ?: remoteBitmap
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape((sizeDp / 2).dp))
            .background(Color(profile.avatarColorHex)),
        contentAlignment = Alignment.Center
    ) {
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = profile.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = profile.name.take(1).uppercase().ifBlank { "P" },
                color = Color.White,
                fontSize = (sizeDp * 0.42f).sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun RemoteControlOverlay(
    state: BrowserUiState,
    viewModel: BrowserViewModel,
    onBack: () -> Unit
) {
    val colors = LocalParrotColors.current
    val dev = state.connectedRemoteDevice
    val st = state.remoteStatus
    var searchQuery by remember { mutableStateOf("") }
    var remoteMode by remember { mutableStateOf(0) } // 0 = Música y Resultados, 1 = Panel Táctil, 2 = D-Pad / Teclado

    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        ChromeSubScreenHeader(
            title = dev?.deviceName ?: "Control Remoto (PC)",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp)
        ) {
            if (dev == null) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surface)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Conecta con tu Parrot Desktop", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("Asegúrate de tener Parrot Desktop abierto en la misma red Wi-Fi.", color = colors.textSecondary, fontSize = 12.5.sp)
                        FlatButton(
                            modifier = Modifier.fillMaxWidth(),
                            text = if (state.remoteScanning) "Buscando PCs..." else "Buscar PCs en red Wi-Fi",
                            icon = VectorIcons.ReloadIcon,
                            bg = colors.primary,
                            fg = colors.onPrimary,
                            onClick = { viewModel.scanRemoteDesktopDevices() }
                        )
                        val myAcc = state.remoteAccount.trim().lowercase()
                        state.remoteDevices.forEach { d ->
                            val isMine = myAcc.isNotEmpty() && d.account.trim().lowercase() == myAcc
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isMine) colors.primarySoft else colors.surfaceMuted)
                                    .clickable { viewModel.connectRemoteDevice(d) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(VectorIcons.DesktopMonitor, null, tint = if (isMine) colors.primary else colors.textSecondary, modifier = Modifier.size(22.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(d.deviceName, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = if (isMine) "Tu cuenta · Conectar directo" else if (d.account.isNotBlank()) "Cuenta: ${d.account} · Requiere PIN" else d.ip,
                                        color = if (isMine) colors.primary else colors.textSecondary,
                                        fontSize = 11.5.sp
                                    )
                                }
                                Text("Conectar", color = colors.primary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            } else {
                // 1. Music Search Bar (controls Desktop YouTube search & returns live results)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.surface)
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(VectorIcons.SearchLens, null, tint = colors.textSecondary, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.sp),
                                cursorBrush = SolidColor(colors.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    if (searchQuery.isNotBlank()) viewModel.searchRemoteMusic(searchQuery)
                                }),
                                decorationBox = { inner ->
                                    if (searchQuery.isEmpty()) Text("Buscar música o video en tu PC...", color = colors.textSecondary, fontSize = 13.5.sp)
                                    inner()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        FlatButton(
                            text = if (state.remoteSearching) "..." else "Buscar",
                            icon = VectorIcons.SearchLens,
                            bg = colors.primary,
                            fg = colors.onPrimary,
                            onClick = { if (searchQuery.isNotBlank()) viewModel.searchRemoteMusic(searchQuery) }
                        )
                    }
                }

                // 1b. 3-Mode Selector: Música/Resultados | Panel Táctil | Control D-Pad
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            0 to "Música",
                            1 to "Panel táctil",
                            2 to "D-Pad / Teclas"
                        ).forEach { (idx, label) ->
                            val selected = remoteMode == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.primary else Color.Transparent)
                                    .clickable { remoteMode = idx }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) colors.onPrimary else colors.textSecondary,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Mode 1: Interactive Mouse Trackpad
                if (remoteMode == 1) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(colors.surface)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Panel táctil (Mouse del PC)", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surfaceMuted)
                                    .pointerInput(dev.deviceId) {
                                        detectTapGestures(
                                            onTap = { viewModel.sendRemoteFastInput("mouse_click") }
                                        )
                                    }
                                    .pointerInput(dev.deviceId) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            val dx = (dragAmount.x * 1.9f).toInt()
                                            val dy = (dragAmount.y * 1.9f).toInt()
                                            if (dx != 0 || dy != 0) {
                                                viewModel.sendRemoteFastInput("mouse_move", mapOf("dx" to dx, "dy" to dy))
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(VectorIcons.DesktopMonitor, null, tint = colors.textSecondary.copy(alpha = 0.55f), modifier = Modifier.size(28.dp))
                                    Text("Desliza para mover el cursor · Toca para clic", color = colors.textSecondary, fontSize = 12.sp)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                FlatButton(
                                    modifier = Modifier.weight(1f),
                                    text = "Clic izq.",
                                    icon = VectorIcons.CheckMark,
                                    bg = colors.primarySoft,
                                    fg = colors.primary,
                                    onClick = { viewModel.sendRemoteFastInput("mouse_click") }
                                )
                                FlatButton(
                                    modifier = Modifier.weight(1f),
                                    text = "Clic der.",
                                    icon = VectorIcons.MoreDots,
                                    bg = colors.surfaceMuted,
                                    fg = colors.textPrimary,
                                    onClick = { viewModel.sendRemoteFastInput("mouse_right_click") }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                FlatButton(
                                    modifier = Modifier.weight(1f),
                                    text = "Subir",
                                    icon = VectorIcons.ChevronUp,
                                    bg = colors.surfaceMuted,
                                    fg = colors.textPrimary,
                                    onClick = { viewModel.sendRemoteFastInput("mouse_scroll", mapOf("dy" to 240)) }
                                )
                                FlatButton(
                                    modifier = Modifier.weight(1f),
                                    text = "Bajar",
                                    icon = VectorIcons.ChevronDown,
                                    bg = colors.surfaceMuted,
                                    fg = colors.textPrimary,
                                    onClick = { viewModel.sendRemoteFastInput("mouse_scroll", mapOf("dy" to -240)) }
                                )
                                FlatButton(
                                    modifier = Modifier.weight(1f),
                                    text = "Atrás",
                                    icon = VectorIcons.BackArrow,
                                    bg = colors.surfaceMuted,
                                    fg = colors.textPrimary,
                                    onClick = { viewModel.sendRemoteCommand("back") }
                                )
                            }
                        }
                    }
                }

                // Mode 2: Directional D-Pad & Tab Keyboard Navigation
                if (remoteMode == 2) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(colors.surface)
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Control direccional y Tabulador", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            // Up
                            Box(
                                modifier = Modifier
                                    .size(width = 76.dp, height = 54.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surfaceMuted)
                                    .clickable { viewModel.sendRemoteFastInput("key_nav", mapOf("key" to "up")) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(VectorIcons.ChevronUp, "Arriba", tint = colors.textPrimary, modifier = Modifier.size(24.dp))
                            }
                            // Left | Enter | Right
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 68.dp, height = 60.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(colors.surfaceMuted)
                                        .clickable { viewModel.sendRemoteFastInput("key_nav", mapOf("key" to "left")) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(VectorIcons.BackArrow, "Izquierda", tint = colors.textPrimary, modifier = Modifier.size(24.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(colors.primary)
                                        .clickable { viewModel.sendRemoteFastInput("key_nav", mapOf("key" to "enter")) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("OK", color = colors.onPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(width = 68.dp, height = 60.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(colors.surfaceMuted)
                                        .clickable { viewModel.sendRemoteFastInput("key_nav", mapOf("key" to "right")) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(VectorIcons.ForwardArrow, "Derecha", tint = colors.textPrimary, modifier = Modifier.size(24.dp))
                                }
                            }
                            // Down
                            Box(
                                modifier = Modifier
                                    .size(width = 76.dp, height = 54.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surfaceMuted)
                                    .clickable { viewModel.sendRemoteFastInput("key_nav", mapOf("key" to "down")) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(VectorIcons.ChevronDown, "Abajo", tint = colors.textPrimary, modifier = Modifier.size(24.dp))
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                FlatButton(
                                    modifier = Modifier.weight(1f),
                                    text = "Tab ant.",
                                    icon = VectorIcons.BackArrow,
                                    bg = colors.surfaceMuted,
                                    fg = colors.textPrimary,
                                    onClick = { viewModel.sendRemoteFastInput("key_nav", mapOf("key" to "shift_tab")) }
                                )
                                FlatButton(
                                    modifier = Modifier.weight(1f),
                                    text = "Tab sig.",
                                    icon = VectorIcons.ForwardArrow,
                                    bg = colors.primarySoft,
                                    fg = colors.primary,
                                    onClick = { viewModel.sendRemoteFastInput("key_nav", mapOf("key" to "tab")) }
                                )
                                FlatButton(
                                    modifier = Modifier.weight(1f),
                                    text = "Atrás",
                                    icon = VectorIcons.BackArrow,
                                    bg = colors.surfaceMuted,
                                    fg = colors.textPrimary,
                                    onClick = { viewModel.sendRemoteCommand("back") }
                                )
                            }
                        }
                    }
                }

                // 2. Audio-Only Player Card (NO video stream — thumbnail, title, duration, transport & nav)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surface)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceMuted),
                                contentAlignment = Alignment.Center
                            ) {
                                val thumb = state.remoteThumbBitmap
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb,
                                        contentDescription = "Miniatura",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(R.drawable.ic_launcher_parrot),
                                        contentDescription = null,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = st.title.ifBlank { st.tabTitle.ifBlank { "Sin reproducción activa" } },
                                    color = colors.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = st.artist.ifBlank { dev.deviceName },
                                    color = colors.textSecondary,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (st.isPlaying) "Reproduciendo en ${dev.deviceName}" else "En pausa · ${dev.deviceName}",
                                    color = colors.primary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        // Duration & Interactive Seek Bar
                        val safeDuration = st.duration.takeIf { it > 0.5 } ?: 1.0
                        val safePos = st.currentTime.coerceIn(0.0, safeDuration)
                        Column {
                            Slider(
                                value = safePos.toFloat(),
                                onValueChange = { newPos ->
                                    viewModel.sendRemoteCommand("seek_to", mapOf("time" to newPos.toDouble()))
                                },
                                valueRange = 0f..safeDuration.toFloat(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(formatRemoteTime(st.currentTime), color = colors.textSecondary, fontSize = 11.5.sp)
                                Text(formatRemoteTime(st.duration), color = colors.textSecondary, fontSize = 11.5.sp)
                            }
                        }

                        // Primary Transport Controls: Prev | -10s | Play/Pause | +10s | Next (crisp native media icons)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceMuted)
                                    .clickable { viewModel.sendRemoteCommand("prev") },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(VectorIcons.SkipPrevious, "Anterior", tint = colors.textPrimary, modifier = Modifier.size(22.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceMuted)
                                    .clickable { viewModel.sendRemoteCommand("seek_rel", mapOf("delta" to -10.0)) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(VectorIcons.Rewind10, "-10s", tint = colors.textPrimary, modifier = Modifier.size(21.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(colors.primary)
                                    .clickable { viewModel.sendRemoteCommand("play_pause") },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (st.isPlaying) VectorIcons.PauseBars else VectorIcons.PlayTriangle,
                                    contentDescription = if (st.isPlaying) "Pausa" else "Reproducir",
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceMuted)
                                    .clickable { viewModel.sendRemoteCommand("seek_rel", mapOf("delta" to 10.0)) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(VectorIcons.Forward10, "+10s", tint = colors.textPrimary, modifier = Modifier.size(21.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceMuted)
                                    .clickable { viewModel.sendRemoteCommand("next") },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(VectorIcons.SkipNext, "Siguiente", tint = colors.textPrimary, modifier = Modifier.size(22.dp))
                            }
                        }

                        // Navigation Controls: Retroceder (Back) | Enter | Silenciar | Desconectar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Atrás",
                                icon = VectorIcons.BackArrow,
                                bg = colors.surfaceMuted,
                                fg = colors.textPrimary,
                                onClick = { viewModel.sendRemoteCommand("back") }
                            )
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = "Enter",
                                icon = VectorIcons.CheckMark,
                                bg = colors.primarySoft,
                                fg = colors.primary,
                                onClick = { viewModel.sendRemoteCommand("enter") }
                            )
                            FlatButton(
                                modifier = Modifier.weight(1f),
                                text = if (st.isMuted) "Sonido" else "Silenc.",
                                icon = VectorIcons.Headphones,
                                bg = if (st.isMuted) colors.dangerSoft else colors.surfaceMuted,
                                fg = if (st.isMuted) colors.danger else colors.textPrimary,
                                onClick = { viewModel.sendRemoteCommand("mute") }
                            )
                        }

                        // Volume Slider + Disconnect
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Vol", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Slider(
                                value = st.volume.toFloat().coerceIn(0f, 1f),
                                onValueChange = { v ->
                                    viewModel.sendRemoteCommand("volume", mapOf("value" to v.toDouble()))
                                },
                                valueRange = 0f..1f,
                                modifier = Modifier.weight(1f)
                            )
                            FlatButton(
                                text = "Cambiar PC",
                                icon = VectorIcons.DesktopMonitor,
                                bg = colors.surfaceMuted,
                                fg = colors.textSecondary,
                                onClick = {
                                    viewModel.disconnectRemoteDevice()
                                    viewModel.scanRemoteDesktopDevices()
                                }
                            )
                        }
                    }
                }

                // 3. Search Results List (real thumbnails, duration badge, title, channel & Play button)
                if (state.remoteSearching) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .padding(18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Buscando resultados en YouTube...", color = colors.textSecondary, fontSize = 13.sp)
                        }
                    }
                }
                if (st.searchResults.isNotEmpty()) {
                    item {
                        Text(
                            text = "Resultados de YouTube (${st.searchResults.size})",
                            color = colors.textPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(st.searchResults, key = { it.videoId }) { res ->
                        val resThumb = state.remoteResultThumbs[res.videoId]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .clickable {
                                    viewModel.sendRemoteCommand("open_url", mapOf("url" to res.url, "title" to res.title))
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 108.dp, height = 62.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceMuted),
                                contentAlignment = Alignment.Center
                            ) {
                                if (resThumb != null) {
                                    Image(
                                        bitmap = resThumb,
                                        contentDescription = res.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(VectorIcons.Headphones, null, tint = colors.textSecondary, modifier = Modifier.size(22.dp))
                                }
                                if (res.duration.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(Color.Black.copy(alpha = 0.78f))
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        Text(res.duration, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(res.title, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = res.channel.ifBlank { "YouTube" },
                                    color = colors.textSecondary,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.primarySoft)
                                    .clickable {
                                        viewModel.sendRemoteCommand("open_url", mapOf("url" to res.url, "title" to res.title))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(VectorIcons.PlayTriangle, "Reproducir", tint = colors.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SariLogoBadge(sizeDp: Int = 28) {
    Image(
        painter = painterResource(R.drawable.ic_sari_logo),
        contentDescription = "Sari AI",
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape),
        contentScale = ContentScale.Crop
    )
}

@Composable
private fun SariAiOverlay(
    state: BrowserUiState,
    viewModel: BrowserViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalParrotColors.current
    val isDark = state.isDarkTheme
    val bgMain = if (state.themeFrameColorHex != 0L && !isDark) Color(state.themeFrameColorHex) else if (isDark) Color(0xFF212121) else colors.bg
    val bgSide = if (isDark) Color(0xFF171717) else colors.surface
    val bgPill = if (isDark) Color(0xFF2F2F2F) else colors.surfaceMuted
    val txtMain = if (isDark) Color(0xFFECECEC) else colors.textPrimary
    val txtSub = if (isDark) Color(0xFF9B9B9B) else colors.textSecondary
    val sariPurple = Color(0xFF7C3AED)
    val sariPurpleSoft = Color(0x2E7C3AED)

    val speakPulse by rememberInfiniteTransition(label = "sariSpeakAnim").animateFloat(
        initialValue = 0.96f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(720), RepeatMode.Reverse),
        label = "sariSpeakScale"
    )

    var inputText by remember { mutableStateOf("") }
    var includePage by remember { mutableStateOf(false) }
    var sidebarOpen by remember { mutableStateOf(false) }
    var pendingVoiceAction by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addSariAttachments(uris)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            viewModel.setSariCameraFrame(bmp)
            if (state.sariCallActive) {
                viewModel.sendSariMessage("Mira lo que te muestro con la cámara y descríbemelo o ayúdame con esto.", includePageContext = false, autoSpeakOnFinish = true)
            }
        }
    }

    val camPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) cameraLauncher.launch(null)
    }

    fun openSariCamera() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) cameraLauncher.launch(null) else camPermLauncher.launch(Manifest.permission.CAMERA)
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            when (pendingVoiceAction) {
                "call" -> viewModel.setSariCallActive(true)
                "dictate" -> viewModel.startSariVoiceListening(autoSend = false) { spoken ->
                    inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
                }
            }
        }
        pendingVoiceAction = null
    }

    fun ensureMicAndRun(mode: String) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            if (mode == "call") {
                viewModel.setSariCallActive(true)
            } else {
                viewModel.startSariVoiceListening(autoSend = false) { spoken ->
                    inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
                }
            }
        } else {
            pendingVoiceAction = mode
            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgMain)
    ) {
        if (state.sariCallActive && !state.sariCallMinimized) {
            // Organic ChatGPT-style Hands-Free Voice Call Mode with Study Mode & Minimize!
            val rmsScale by animateFloatAsState(
                targetValue = 1f + (state.sariVoiceRms * 0.32f),
                animationSpec = tween(90),
                label = "sariRmsOrb"
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isDark) Color(0xFF0D0D10) else Color(0xFFFAFAFC))
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SariLogoBadge(sizeDp = 28)
                            Text(
                                if (state.sariStudyMode) "Sari · Modo Estudio" else "Sari · Llamada",
                                color = txtMain,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(bgPill)
                                .clickable { viewModel.setSariCallMinimized(true) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("▾ Minimizar", color = txtMain, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (state.sariStudyMode) sariPurple else bgPill)
                                .clickable { viewModel.toggleSariStudyMode() }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                if (state.sariStudyMode) "🎓 Modo Estudio: Activo" else "🎓 Modo Estudio",
                                color = if (state.sariStudyMode) Color.White else txtMain,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            listOf(
                                "femenina" to "Dalia",
                                "salome" to "Salomé",
                                "camila" to "Camila",
                                "masculina" to "Jorge",
                                "alvaro" to "Álvaro",
                                "neutral" to "Paloma"
                            ).forEach { (k, lbl) ->
                                val sel = state.sariPersona == k
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (sel) sariPurple else bgPill)
                                        .clickable { viewModel.setSariPersona(k) }
                                        .padding(horizontal = 9.dp, vertical = 5.dp)
                                ) {
                                    Text(lbl, color = if (sel) Color.White else txtSub, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    if (state.sariCameraPreview != null) {
                        Box(
                            modifier = Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color.Black)
                        ) {
                            Image(
                                bitmap = state.sariCameraPreview,
                                contentDescription = "Vista cámara Sari",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xAA000000))
                                    .clickable { viewModel.setSariCameraFrame(null) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("✕", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(164.dp)
                                .scale(rmsScale)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(Color(0xFFE9D5FF), Color(0xFFA855F7), Color(0xFF581C87))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            SariLogoBadge(sizeDp = 86)
                        }
                    }
                    Text(
                        text = state.sariCallSubtitle,
                        color = txtMain,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(if (state.sariCameraPreview != null) sariPurple else bgPill)
                            .clickable { openSariCamera() },
                        contentAlignment = Alignment.Center
                    ) {
                        SariCameraIcon(tint = if (state.sariCameraPreview != null) Color.White else txtMain)
                    }
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(if (state.sariMicActive) sariPurple else bgPill)
                            .clickable { viewModel.startSariVoiceListening(autoSend = true) },
                        contentAlignment = Alignment.Center
                    ) {
                        SariMicIcon(tint = if (state.sariMicActive) Color.White else txtMain)
                    }
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(bgPill)
                            .clickable { viewModel.stopSariSpeech() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Mute", color = txtMain, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444))
                            .clickable { viewModel.setSariCallActive(false) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✕", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            // Main ChatGPT-style Column with smooth keyboard Motion animation
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .animateContentSize(spring(dampingRatio = 0.85f, stiffness = 360f))
            ) {
                // Top Bar (Hamburger History + Sari Title + New Chat + Close)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bgMain)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bgPill)
                            .clickable { sidebarOpen = !sidebarOpen },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("☰", color = txtMain, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    SariLogoBadge(sizeDp = 26)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sari", color = txtMain, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(state.sariStatus, color = txtSub, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(bgPill)
                            .clickable { viewModel.newSariChat() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("✎ Nuevo", color = txtMain, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Minimized Live Call Floating Bar (lets user attach files/links while staying on the call!)
                if (state.sariCallActive && state.sariCallMinimized) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(sariPurpleSoft)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.scale(speakPulse)) { SariLogoBadge(sizeDp = 22) }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (state.sariStudyMode) "🎓 Modo Estudio en llamada" else "Llamada con Sari en curso",
                                color = txtMain,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Adjunta archivos o envía links aquí",
                                color = txtSub,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(sariPurple)
                                .clickable { viewModel.setSariCallMinimized(false) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text("Expandir", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEF4444))
                                .clickable { viewModel.setSariCallActive(false) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("✕", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Messages or ChatGPT Empty State
                if (state.sariMessages.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        SariLogoBadge(sizeDp = 56)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text("¿En qué te puedo ayudar?", color = txtMain, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(18.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val chips = listOf(
                                "Resumir página" to ("Resume de forma clara y estructurada la página actual." to true),
                                "Crear Word" to ("Crea un documento Word (.docx) profesional sobre: " to false),
                                "Crear Excel" to ("Crea una hoja Excel (.xlsx) organizada con datos sobre: " to false),
                                "PowerPoint" to ("Crea una presentación PowerPoint (.pptx) sobre: " to false),
                                "Guía PDF" to ("Crea una guía de estudio lista para PDF sobre: " to false),
                                "Diseño Canva" to ("Diseña una plantilla visual decorada estilo Canva sobre: " to false)
                            )
                            items(chips) { (lbl, pair) ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(bgPill)
                                        .clickable {
                                            if (pair.second) viewModel.sendSariMessage(pair.first, includePageContext = true)
                                            else inputText = pair.first
                                        }
                                        .padding(horizontal = 13.dp, vertical = 8.dp)
                                ) {
                                    Text(lbl, color = txtMain, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(vertical = 10.dp)
                    ) {
                        items(state.sariMessages) { msg ->
                            val isUser = msg.role == "user"
                            if (isUser) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .widthIn(max = 295.dp)
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(bgPill)
                                            .padding(horizontal = 15.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (msg.attachmentsCount > 0) {
                                            Text("📎 ${msg.attachmentsCount} archivo(s) adjunto(s)", color = Color(0xFFC084FC), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        SelectionContainer {
                                            Text(msg.content, color = txtMain, fontSize = 14.sp)
                                        }
                                    }
                                    Text(
                                        "Copiar",
                                        color = txtSub,
                                        fontSize = 11.sp,
                                        modifier = Modifier
                                            .padding(end = 8.dp)
                                            .clickable {
                                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cb?.setPrimaryClip(ClipData.newPlainText("Usuario", msg.content))
                                            }
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(modifier = Modifier.scale(if (state.sariSpeaking) speakPulse else 1f)) {
                                        SariLogoBadge(sizeDp = 26)
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (msg.workSteps.isNotEmpty()) {
                                            var stepsOpen by remember(msg.timestamp) { mutableStateOf(false) }
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(bgPill)
                                                    .animateContentSize(spring(dampingRatio = 0.85f, stiffness = 360f))
                                                    .clickable { stepsOpen = !stepsOpen }
                                                    .padding(horizontal = 11.dp, vertical = 7.dp),
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text("✦", color = Color(0xFFC084FC), fontSize = 11.sp)
                                                    Text(
                                                        "Sari completó ${msg.workSteps.size} paso(s)${if (msg.totalMs > 0) " · ${(msg.totalMs / 1000).coerceAtLeast(1)}s" else ""}",
                                                        color = txtSub,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Text(if (stepsOpen) "▴" else "▾", color = txtSub, fontSize = 11.sp)
                                                }
                                                if (stepsOpen) {
                                                    msg.workSteps.forEach { st ->
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                                                        ) {
                                                            Text("✓", color = Color(0xFF22C55E), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(st.label, color = txtMain, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                                                if (st.detail.isNotBlank()) {
                                                                    Text(st.detail, color = txtSub, fontSize = 10.5.sp)
                                                                }
                                                            }
                                                            Text("${(st.elapsedMs / 1000).coerceAtLeast(1)}s", color = txtSub, fontSize = 10.sp)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        SelectionContainer {
                                            Text(
                                                text = parseSariMarkdown(msg.content, sariPurple),
                                                color = txtMain,
                                                fontSize = 14.sp,
                                                lineHeight = 21.sp
                                            )
                                        }
                                        msg.generatedFiles.forEach { file: SariGeneratedFile ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(bgPill)
                                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(file.title, color = txtMain, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text("${file.kind} · ${file.fileName}", color = txtSub, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(sariPurple)
                                                        .clickable { viewModel.openSariGeneratedFile(file) }
                                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                                ) {
                                                    Text("Abrir", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(bgMain)
                                                        .clickable { viewModel.shareSariGeneratedFile(file) }
                                                        .padding(horizontal = 9.dp, vertical = 5.dp)
                                                ) {
                                                    Text("Enviar", color = txtMain, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text(
                                                "Copiar",
                                                color = txtSub,
                                                fontSize = 11.5.sp,
                                                modifier = Modifier.clickable {
                                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cb?.setPrimaryClip(ClipData.newPlainText("Sari", msg.content))
                                                }
                                            )
                                            Text(
                                                "Escuchar",
                                                color = txtSub,
                                                fontSize = 11.5.sp,
                                                modifier = Modifier.clickable { viewModel.speakSariText(msg.content) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (state.sariLoading) {
                            item {
                                var liveExpanded by remember { mutableStateOf(true) }
                                var liveElapsedSec by remember(state.sariWorkStartedMs) { mutableLongStateOf(1L) }
                                LaunchedEffect(state.sariLoading, state.sariWorkStartedMs) {
                                    while (state.sariLoading) {
                                        if (state.sariWorkStartedMs > 0L) {
                                            liveElapsedSec = ((System.currentTimeMillis() - state.sariWorkStartedMs) / 1000L).coerceAtLeast(1L)
                                        }
                                        kotlinx.coroutines.delay(500L)
                                    }
                                }
                                val shimmerX by rememberInfiniteTransition(label = "sariShimmer").animateFloat(
                                    initialValue = -180f,
                                    targetValue = 620f,
                                    animationSpec = infiniteRepeatable(tween(1700), RepeatMode.Restart),
                                    label = "sariShimmerPos"
                                )
                                val shimmerBrush = Brush.linearGradient(
                                    colors = listOf(txtSub, Color.White, txtSub),
                                    start = Offset(shimmerX, 0f),
                                    end = Offset(shimmerX + 190f, 0f)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(modifier = Modifier.scale(speakPulse)) { SariLogoBadge(sizeDp = 24) }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(bgPill)
                                            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = 360f))
                                            .clickable { liveExpanded = !liveExpanded }
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = state.sariStatus.ifBlank { "Trabajando en tu solicitud..." },
                                                style = TextStyle(brush = shimmerBrush, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val etaTxt = if (state.sariEtaSecs > 0) " · ~${state.sariEtaSecs}s" else ""
                                            Text("${liveElapsedSec}s$etaTxt ${if (liveExpanded) "▴" else "▾"}", color = txtSub, fontSize = 10.5.sp)
                                        }
                                        if (liveExpanded && state.sariLiveSteps.isNotEmpty()) {
                                            state.sariLiveSteps.forEach { st ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                                ) {
                                                    val dotColor = when (st.state) {
                                                        "done" -> Color(0xFF22C55E)
                                                        "retry" -> Color(0xFFF59E0B)
                                                        else -> Color(0xFFA855F7)
                                                    }
                                                    val sym = when (st.state) {
                                                        "done" -> "✓"
                                                        "retry" -> "↻"
                                                        else -> "●"
                                                    }
                                                    Text(sym, color = dotColor, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(st.label, color = txtMain, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                                        if (st.detail.isNotBlank()) {
                                                            Text(st.detail, color = txtSub, fontSize = 10.5.sp)
                                                        }
                                                    }
                                                    Text("${(st.elapsedMs / 1000).coerceAtLeast(0)}s", color = txtSub, fontSize = 10.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Unlimited attachments strip
                if (state.sariAttachments.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(state.sariAttachments.indices.toList()) { idx ->
                            val att = state.sariAttachments[idx]
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(bgPill)
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("📎 ${att.name}", color = txtMain, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp))
                                Text("✕", color = txtSub, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { viewModel.removeSariAttachment(idx) })
                            }
                        }
                    }
                }

                // Smart Clipboard Paste suggestion chip (text, image, or document URI!)
                val clipMgr = remember(context) { context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager }
                val primaryClip = if (inputText.isEmpty()) runCatching { clipMgr?.primaryClip }.getOrNull() else null
                val clipItem = if (primaryClip != null && primaryClip.itemCount > 0) primaryClip.getItemAt(0) else null
                val clipUri = clipItem?.uri
                val clipTxt = clipItem?.text?.toString()?.trim()
                if (clipUri != null || !clipTxt.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(sariPurpleSoft)
                                .clickable {
                                    if (clipUri != null) {
                                        viewModel.addSariAttachments(listOf(clipUri))
                                    } else if (!clipTxt.isNullOrBlank()) {
                                        inputText = clipTxt
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (clipUri != null) "Pegar imagen o archivo copiado" else "Pegar: ${clipTxt!!.take(28)}${if (clipTxt.length > 28) "…" else ""}",
                                color = Color(0xFFC084FC),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // ChatGPT Pill Composer
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(bgPill)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (state.sariMicActive) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .scale(1f + state.sariVoiceRms * 0.6f)
                                    .clip(CircleShape)
                                    .background(Color(0xFFA855F7))
                            )
                            Text(
                                text = state.sariPartialTranscript.ifBlank { "Escuchando tu voz..." },
                                color = txtMain,
                                fontSize = 13.5.sp,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(sariPurple)
                                    .clickable { viewModel.stopSariVoiceListening() }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text("Listo", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)) {
                            if (inputText.isEmpty()) {
                                Text("Pregunta lo que quieras a Sari...", color = txtSub, fontSize = 14.5.sp)
                            }
                            BasicTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                textStyle = TextStyle(color = txtMain, fontSize = 14.5.sp),
                                cursorBrush = SolidColor(sariPurple),
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { filePicker.launch(arrayOf("*/*")) },
                                contentAlignment = Alignment.Center
                            ) {
                                SariPlusIcon(tint = txtMain)
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (state.sariCameraPreview != null) sariPurpleSoft else Color.Transparent)
                                    .clickable { openSariCamera() },
                                contentAlignment = Alignment.Center
                            ) {
                                SariCameraIcon(tint = if (state.sariCameraPreview != null) sariPurple else txtSub)
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (includePage) sariPurpleSoft else Color.Transparent)
                                    .clickable { includePage = !includePage }
                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SariGlobeIcon(tint = if (includePage) Color(0xFFC084FC) else txtSub)
                                Text(
                                    "Web",
                                    color = if (includePage) Color(0xFFC084FC) else txtSub,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (state.sariMicActive) sariPurpleSoft else Color.Transparent)
                                    .clickable { ensureMicAndRun("dictate") },
                                contentAlignment = Alignment.Center
                            ) {
                                SariMicIcon(tint = if (state.sariMicActive) sariPurple else txtMain)
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) Color.White else Color(0xFF0D0D0D))
                                    .clickable { ensureMicAndRun("call") },
                                contentAlignment = Alignment.Center
                            ) {
                                SariWaveIcon(tint = if (isDark) Color(0xFF0D0D0D) else Color.White)
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (state.sariLoading) bgMain else sariPurple)
                                    .clickable(enabled = !state.sariLoading) {
                                        val toSend = inputText
                                        inputText = ""
                                        viewModel.sendSariMessage(toSend, includePageContext = includePage)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                SariSendArrowIcon(tint = Color.White)
                            }
                        }
                    }
                }
            }

            // Slide-in ChatGPT History Sidebar Drawer
            if (sidebarOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x88000000))
                        .clickable { sidebarOpen = false }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .fillMaxSize()
                            .background(bgSide)
                            .clickable(enabled = false) {}
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SariLogoBadge(sizeDp = 26)
                                Text("Historial de Sari", color = txtMain, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bgPill)
                                    .clickable {
                                        viewModel.newSariChat()
                                        sidebarOpen = false
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("+ Nuevo", color = txtMain, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (state.sariThreads.isEmpty()) {
                                item {
                                    Text("Tus chats aparecerán aquí.", color = txtSub, fontSize = 12.5.sp, modifier = Modifier.padding(8.dp))
                                }
                            }
                            items(state.sariThreads) { th ->
                                val active = th.id == state.sariActiveThreadId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) bgPill else Color.Transparent)
                                        .clickable {
                                            viewModel.selectSariThread(th.id)
                                            sidebarOpen = false
                                        }
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(th.title, color = txtMain, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text(
                                        "✕",
                                        color = txtSub,
                                        fontSize = 12.sp,
                                        modifier = Modifier
                                            .padding(start = 8.dp)
                                            .clickable { viewModel.deleteSariThread(th.id) }
                                    )
                                }
                            }
                        }
                        Text("Voz natural de Sari:", color = txtSub, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "femenina" to "Dalia",
                                "salome" to "Salomé",
                                "camila" to "Camila",
                                "masculina" to "Jorge",
                                "alvaro" to "Álvaro",
                                "neutral" to "Paloma"
                            ).forEach { (k, lbl) ->
                                val sel = state.sariPersona == k
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (sel) sariPurple else bgPill)
                                        .clickable { viewModel.setSariPersona(k) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(lbl, color = if (sel) Color.White else txtMain, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SariPlusIcon(tint: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val sw = 2.dp.toPx()
        drawLine(tint, Offset(size.width / 2f, size.height * 0.18f), Offset(size.width / 2f, size.height * 0.82f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.18f, size.height / 2f), Offset(size.width * 0.82f, size.height / 2f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun SariMicIcon(tint: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val sw = 1.8.dp.toPx()
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.34f, h * 0.12f),
            size = androidx.compose.ui.geometry.Size(w * 0.32f, h * 0.44f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.16f, w * 0.16f),
            style = Stroke(width = sw)
        )
        drawArc(
            color = tint,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.20f, h * 0.28f),
            size = androidx.compose.ui.geometry.Size(w * 0.60f, h * 0.44f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        drawLine(tint, Offset(w * 0.50f, h * 0.72f), Offset(w * 0.50f, h * 0.88f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.34f, h * 0.88f), Offset(w * 0.66f, h * 0.88f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun SariWaveIcon(tint: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val sw = 2.1.dp.toPx()
        val w = size.width
        val h = size.height
        val heights = listOf(0.32f, 0.62f, 0.84f, 0.56f, 0.32f)
        heights.forEachIndexed { idx, frac ->
            val x = w * (0.16f + idx * 0.17f)
            val half = h * frac / 2f
            drawLine(tint, Offset(x, h / 2f - half), Offset(x, h / 2f + half), strokeWidth = sw, cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun SariSendArrowIcon(tint: Color) {
    Canvas(modifier = Modifier.size(17.dp)) {
        val sw = 2.2.dp.toPx()
        val w = size.width
        val h = size.height
        drawLine(tint, Offset(w * 0.50f, h * 0.80f), Offset(w * 0.50f, h * 0.22f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.24f, h * 0.46f), Offset(w * 0.50f, h * 0.20f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.76f, h * 0.46f), Offset(w * 0.50f, h * 0.20f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun SariGlobeIcon(tint: Color) {
    Canvas(modifier = Modifier.size(15.dp)) {
        val sw = 1.5.dp.toPx()
        val r = size.minDimension * 0.42f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(tint, radius = r, center = c, style = Stroke(width = sw))
        drawLine(tint, Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = sw)
        drawOval(
            color = tint,
            topLeft = Offset(c.x - r * 0.48f, c.y - r),
            size = androidx.compose.ui.geometry.Size(r * 0.96f, r * 2f),
            style = Stroke(width = sw)
        )
    }
}

@Composable
private fun SariCameraIcon(tint: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val sw = 1.7.dp.toPx()
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.10f, h * 0.26f),
            size = androidx.compose.ui.geometry.Size(w * 0.80f, h * 0.56f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            style = Stroke(width = sw)
        )
        drawCircle(tint, radius = w * 0.16f, center = Offset(w * 0.50f, h * 0.54f), style = Stroke(width = sw))
    }
}

private fun parseSariMarkdown(raw: String, accent: Color): AnnotatedString {
    return buildAnnotatedString {
        val lines = raw.split("\n")
        lines.forEachIndexed { lineIdx, origLine ->
            val trimmed = origLine.trimStart()
            val (content, isHeading) = when {
                trimmed.startsWith("### ") -> trimmed.removePrefix("### ") to true
                trimmed.startsWith("## ") -> trimmed.removePrefix("## ") to true
                trimmed.startsWith("# ") -> trimmed.removePrefix("# ") to true
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> ("• " + trimmed.drop(2)) to false
                else -> origLine to false
            }
            if (isHeading) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 15.5.sp)) {
                    appendInlineMarkdown(content, accent)
                }
            } else {
                appendInlineMarkdown(content, accent)
            }
            if (lineIdx < lines.lastIndex) append("\n")
        }
    }
}

private fun AnnotatedString.Builder.appendInlineMarkdown(text: String, accent: Color) {
    val tokenRx = Regex("(`[^`]+`|\\*\\*[^*]+\\*\\*|\\*[^*\\n]+\\*)")
    var cursor = 0
    for (m in tokenRx.findAll(text)) {
        if (m.range.first > cursor) {
            append(text.substring(cursor, m.range.first))
        }
        val tok = m.value
        when {
            tok.startsWith("`") && tok.endsWith("`") -> {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = accent, fontWeight = FontWeight.Medium)) {
                    append(tok.drop(1).dropLast(1))
                }
            }
            tok.startsWith("**") && tok.endsWith("**") -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(tok.drop(2).dropLast(2))
                }
            }
            tok.startsWith("*") && tok.endsWith("*") -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(tok.drop(1).dropLast(1))
                }
            }
            else -> append(tok)
        }
        cursor = m.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}
