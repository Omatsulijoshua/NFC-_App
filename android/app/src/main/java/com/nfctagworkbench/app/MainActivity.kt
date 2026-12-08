package com.nfctagworkbench.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.nfc.NfcAdapter
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.nfctagworkbench.app.ads.AdMobManager
import com.nfctagworkbench.app.ui.BannerTone
import com.nfctagworkbench.app.ui.NfcHardwareStatus
import com.nfctagworkbench.app.ui.OperationBanner
import com.nfctagworkbench.app.ui.WorkbenchTab
import com.nfctagworkbench.app.ui.WorkbenchViewModel
import com.nfctagworkbench.app.ui.components.AdMobBanner
import com.nfctagworkbench.app.ui.screens.HistoryScreen
import com.nfctagworkbench.app.ui.screens.ReadScreen
import com.nfctagworkbench.app.ui.screens.SettingsScreen
import com.nfctagworkbench.app.ui.screens.ToolsScreen
import com.nfctagworkbench.app.ui.screens.WriteScreen
import com.nfctagworkbench.app.ui.theme.NfcTagWorkbenchTheme
import com.nfctagworkbench.app.ui.theme.WorkbenchColors
import com.nfctagworkbench.diagnostic.DiagnosticReport

class MainActivity : ComponentActivity() {

    private val viewModel: WorkbenchViewModel by viewModels()
    private var nfcAdapter: NfcAdapter? = null

    private val readerCallback = NfcAdapter.ReaderCallback { tag ->
        viewModel.onTagDiscovered(tag)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        super.onCreate(savedInstanceState)
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        refreshNfcStatus()
        AdMobManager.requestConsentAndInitialize(this)

        setContent {
            NfcTagWorkbenchTheme {
                WorkbenchAppScaffold(
                    viewModel = viewModel,
                    onOpenNfcSettings = ::openNfcSettings,
                    onOpenAdPrivacyOptions = { AdMobManager.showPrivacyOptions(this) },
                    onCopyText = ::copyToClipboard,
                    onOpenUri = ::openExternalUri,
                    onShareJson = ::shareReportJson,
                    onShareText = ::shareReportText
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshNfcStatus()
        enableForegroundReaderMode()
    }

    override fun onPause() {
        super.onPause()
        disableForegroundReaderMode()
    }

    private fun refreshNfcStatus() {
        val adapter = nfcAdapter
        val status = when {
            adapter == null -> NfcHardwareStatus.UNSUPPORTED
            !adapter.isEnabled -> NfcHardwareStatus.DISABLED
            else -> NfcHardwareStatus.ENABLED
        }
        viewModel.updateNfcStatus(status)
    }

    private fun enableForegroundReaderMode() {
        val adapter = nfcAdapter ?: return
        if (!adapter.isEnabled) return
        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_NFC_BARCODE
        val extras = Bundle().apply {
            putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, 250)
        }
        runCatching {
            adapter.enableReaderMode(this, readerCallback, flags, extras)
        }
    }

    private fun disableForegroundReaderMode() {
        runCatching {
            nfcAdapter?.disableReaderMode(this)
        }
    }

    private fun openNfcSettings() {
        val intent = Intent(Settings.ACTION_NFC_SETTINGS)
        runCatching { startActivity(intent) }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
    }

    private fun copyToClipboard(label: String, text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(this, "Copied $label", Toast.LENGTH_SHORT).show()
    }

    private fun openExternalUri(uriString: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString))
        runCatching { startActivity(intent) }.onFailure {
            Toast.makeText(this, "No app available to open link", Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareReportJson(report: DiagnosticReport) {
        val json = viewModel.exportReportAsJson(report)
        sharePlainText(
            subject = "NFC Tag Workbench Diagnostic (${report.scanId.take(8)}).json",
            body = json
        )
    }

    private fun shareReportText(report: DiagnosticReport) {
        val text = viewModel.exportReportAsText(report)
        sharePlainText(
            subject = "NFC Tag Workbench Report (${report.scanId.take(8)})",
            body = text
        )
    }

    private fun sharePlainText(subject: String, body: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        startActivity(Intent.createChooser(sendIntent, "Export NFC Report"))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkbenchAppScaffold(
    viewModel: WorkbenchViewModel,
    onOpenNfcSettings: () -> Unit,
    onOpenAdPrivacyOptions: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onOpenUri: (String) -> Unit,
    onShareJson: (DiagnosticReport) -> Unit,
    onShareText: (DiagnosticReport) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val privacyOptionsRequired by AdMobManager.privacyOptionsRequired.collectAsState()

    Scaffold(
        containerColor = WorkbenchColors.Canvas,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("NFC Tag Workbench", style = MaterialTheme.typography.titleLarge)
                    }
                },
                actions = {
                    NfcStatusPill(
                        status = state.nfcStatus,
                        onOpenNfcSettings = onOpenNfcSettings
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = WorkbenchColors.Surface,
                    titleContentColor = WorkbenchColors.InkPrimary
                )
            )
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                AdMobBanner()
                NavigationBar(containerColor = WorkbenchColors.Surface) {
                    WorkbenchTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = state.selectedTab == tab,
                            onClick = { viewModel.selectTab(tab) },
                            icon = { Icon(tabIcon(tab), contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            state.banner?.let { banner ->
                BannerCard(
                    banner = banner,
                    onDismiss = viewModel::dismissBanner,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                when (state.selectedTab) {
                    WorkbenchTab.READ -> ReadScreen(
                        state = state,
                        onToggleRevealUid = viewModel::toggleRevealSessionUid,
                        onSaveLabel = viewModel::updateLastTagLabel,
                        onCopyText = onCopyText,
                        onOpenUri = onOpenUri,
                        onShareJson = onShareJson,
                        onShareText = onShareText
                    )
                    WorkbenchTab.WRITE -> WriteScreen(
                        state = state,
                        onAddDraft = viewModel::addDraftToWriteQueue,
                        onRemoveDraft = viewModel::removeDraftFromWriteQueue,
                        onClearQueue = viewModel::clearWriteQueue,
                        onArmWrite = viewModel::armWriteMode,
                        onCancelWrite = viewModel::disarmToReadMode
                    )
                    WorkbenchTab.TOOLS -> ToolsScreen(
                        state = state,
                        onArmClear = viewModel::armClearMode,
                        onArmLock = viewModel::armLockMode,
                        onCancelMode = viewModel::disarmToReadMode
                    )
                    WorkbenchTab.HISTORY -> HistoryScreen(
                        state = state,
                        onSelectFilter = viewModel::setHistoryFilter,
                        onUpdateLabel = viewModel::updateHistoryLabel,
                        onDeleteEntry = viewModel::deleteHistoryEntry,
                        onShareJson = onShareJson,
                        onShareText = onShareText
                    )
                    WorkbenchTab.SETTINGS -> SettingsScreen(
                        state = state,
                        privacyOptionsRequired = privacyOptionsRequired,
                        onToggleMaskUid = viewModel::setMaskUidByDefault,
                        onToggleAutoSave = viewModel::setAutoSaveHistory,
                        onClearAllHistory = viewModel::clearAllHistory,
                        onOpenNfcSettings = onOpenNfcSettings,
                        onOpenAdPrivacyOptions = onOpenAdPrivacyOptions
                    )
                }
            }
        }
    }
}

@Composable
private fun NfcStatusPill(
    status: NfcHardwareStatus,
    onOpenNfcSettings: () -> Unit
) {
    when (status) {
        NfcHardwareStatus.ENABLED -> {
            Surface(
                color = WorkbenchColors.AccentSoft,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.padding(end = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Nfc,
                        contentDescription = null,
                        tint = WorkbenchColors.Accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("NFC On", style = MaterialTheme.typography.labelMedium, color = WorkbenchColors.Accent)
                }
            }
        }
        NfcHardwareStatus.DISABLED -> {
            TextButton(onClick = onOpenNfcSettings) {
                Text("Enable NFC", color = WorkbenchColors.Caution)
            }
        }
        NfcHardwareStatus.UNSUPPORTED -> {
            Surface(
                color = WorkbenchColors.DangerSoft,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.padding(end = 12.dp)
            ) {
                Text(
                    "No NFC",
                    style = MaterialTheme.typography.labelMedium,
                    color = WorkbenchColors.Danger,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun BannerCard(
    banner: OperationBanner,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (bg, border, ink) = when (banner.tone) {
        BannerTone.SUCCESS -> Triple(WorkbenchColors.AccentSoft, WorkbenchColors.Accent, WorkbenchColors.Accent)
        BannerTone.INFO -> Triple(WorkbenchColors.SurfaceMuted, WorkbenchColors.Border, WorkbenchColors.InkPrimary)
        BannerTone.WARNING -> Triple(WorkbenchColors.CautionSoft, WorkbenchColors.Caution, WorkbenchColors.Caution)
        BannerTone.ERROR -> Triple(WorkbenchColors.DangerSoft, WorkbenchColors.Danger, WorkbenchColors.Danger)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = bg),
        border = BorderStroke(1.dp, border),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(banner.title, style = MaterialTheme.typography.titleSmall, color = ink)
                Text(banner.message, style = MaterialTheme.typography.bodySmall, color = WorkbenchColors.InkPrimary)
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
            }
        }
    }
}

private fun tabIcon(tab: WorkbenchTab): ImageVector = when (tab) {
    WorkbenchTab.READ -> Icons.Outlined.Nfc
    WorkbenchTab.WRITE -> Icons.Outlined.EditNote
    WorkbenchTab.TOOLS -> Icons.Outlined.Build
    WorkbenchTab.HISTORY -> Icons.Outlined.History
    WorkbenchTab.SETTINGS -> Icons.Outlined.Settings
}
