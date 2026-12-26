# Graph Report - PRC-wt-battery  (2026-12-26)

## Corpus Check
- 161 files · ~198,008 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 30 file(s) not represented in the graph (top: .xml 13, (none) 4, .cmd 4)

## Summary
- 3325 nodes · 9775 edges · 156 communities (63 shown, 93 thin omitted)
- Extraction: 94% EXTRACTED · 6% INFERRED · 0% AMBIGUOUS · INFERRED: 611 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `52dc3705`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- system_io
- MediaPlaybackActivity
- DeviceAuth
- SessionService
- HostBridge
- .localizedContext
- app.js
- DesktopActivity
- StopBarWindow
- Native
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- admin.mjs
- makeFiles
- android.content.Context
- ScreenView
- Program
- DesktopHost
- DllImport
- AppLockActivity
- SharedPreview.java
- .home
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- MainActivity
- MediaPlaybackService
- makeAuth
- .beginStream
- .work
- PhoneHostService
- UacMonitor
- StopBarFold
- server.mjs
- JSONObject
- PinnedTlsClient.cs
- desktop.mjs
- IntPtr
- link-drive.mjs
- LibFreeRDP
- IAudioClient
- Remote
- GestureProbe
- Override
- PipeStream
- DownloadCheckpoint
- LaptopPoll
- AdminPipeClient
- makeUacAlerts
- .put
- DesktopPower
- AudioEndpoints
- LocalizedActivity
- Display
- Callbacks
- SavedServerEntry
- .filePage
- UacAlertProbe
- .createScreen
- DeviceIdentity
- Override
- DesktopResume
- android.net.Uri
- UacAlerts
- TaskHost
- DesktopPointer
- package.json
- .showPrompt
- session-service-install-paths.ps1
- makeAudit
- UacPoll
- DeviceAuth.java
- IMMDeviceCollection
- FileThumbnails
- MainWindow.xaml.cs
- PrivateServer.App.csproj
- Override
- DesktopKeys
- TwoFinger
- .toast
- PhoneRelayClient
- enable-windows-sign-in.ps1
- fixture.mjs
- Override
- DpapiNative
- RdpSession
- qr.js
- PatternView
- .sendClipboardImage
- .sendClipboardText
- .intent
- FastScrollBar
- StartupManager.QueryStatus
- .share
- PointerMode
- ClientStoreData
- UacAlerts
- PointerProbe.java
- android.content.Intent
- android.app.Instrumentation
- PhoneHostFramesTest
- DownloadCheckpoint
- .onPlayerError
- HostBridge.HandleViewerEvent
- IMMDevice
- android.os.Bundle
- .uploadJob
- fixture
- makeMedia
- FileTransferClient
- android.net.Network
- Override
- TextWatcher

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 160 edges
2. `DesktopActivity` - 134 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 100 edges
5. `HostBridge` - 82 edges
6. `SessionService` - 74 edges
7. `Transfers` - 54 edges
8. `Remote` - 53 edges
9. `ScreenView` - 51 edges
10. `LibFreeRDP` - 50 edges

## Surprising Connections (you probably didn't know these)
- `makeDesktop()` --calls--> `makeAuth()`  [EXTRACTED]
  desktop/desktop.mjs → auth.mjs
- `makeUacAlerts()` --calls--> `failure()`  [EXTRACTED]
  desktop/uac-alerts.mjs → files.mjs
- `makeUacAlerts()` --calls--> `makeLongPoll()`  [EXTRACTED]
  desktop/uac-alerts.mjs → long-poll.mjs
- `serve()` --calls--> `makeUacAlerts()`  [EXTRACTED]
  server.mjs → desktop/uac-alerts.mjs
- `read()` --calls--> `failure()`  [EXTRACTED]
  desktop/uac-alerts.mjs → files.mjs

## Import Cycles
- None detected.

## Communities (156 total, 93 thin omitted)

### Community 3 - "SessionService"
Cohesion: 0.07
Nodes (14): SessionService, ActiveConsoleSession, ConsoleUser, None, Other, Owner, Unknown, RelayMode (+6 more)

### Community 4 - "HostBridge"
Cohesion: 0.10
Nodes (8): Identity, HostBridge, CanCaptureViewerKeys, Ui, ViewerTransfer, Download, Id, Progress

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 9 - "StopBarWindow"
Cohesion: 0.09
Nodes (15): FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText, ViewOnlyButton (+7 more)

### Community 10 - "Native"
Cohesion: 0.10
Nodes (6): Native, Input, InputValue, KeyboardInput, MouseInput, VisitWindow

### Community 11 - "FileListAdapter"
Cohesion: 0.08
Nodes (5): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener

### Community 12 - "PhoneHostProjection"
Cohesion: 0.12
Nodes (3): PhoneHostFrames, PhoneHostProjection, Listener

### Community 13 - "failure"
Cohesion: 0.14
Nodes (38): execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet(), control() (+30 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (8): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, WebView2

### Community 17 - "admin.mjs"
Cohesion: 0.16
Nodes (19): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+11 more)

### Community 18 - "makeFiles"
Cohesion: 0.12
Nodes (42): allowedKinds, child(), chunkSize, exists(), inside(), makeFiles(), cacheGet(), cacheSet() (+34 more)

### Community 19 - "android.content.Context"
Cohesion: 0.17
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 21 - "Program"
Cohesion: 0.11
Nodes (4): PcmHeader, BlockAlign, RdpLauncher, Program

### Community 22 - "DesktopHost"
Cohesion: 0.06
Nodes (10): DesktopHost, ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams (+2 more)

### Community 23 - "DllImport"
Cohesion: 0.10
Nodes (5): ProcessInformation, StartupInfo, PointerWindow, ViewerWindowInput, HookProc

### Community 25 - "SharedPreview.java"
Cohesion: 0.08
Nodes (5): PhoneStorage, SharedPreview, Entry, Stream, TailscaleApp

### Community 28 - "PinnedTlsClient"
Cohesion: 0.07
Nodes (11): ClientTransferProgress, FileTransferClient, PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader (+3 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.11
Nodes (25): boundedSize(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate(), log() (+17 more)

### Community 33 - "makeAuth"
Cohesion: 0.17
Nodes (31): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+23 more)

### Community 37 - "PhoneHostService"
Cohesion: 0.05
Nodes (7): PhoneControlService, PhoneHostService, Capture, Link, PhoneHostProjection.Listener, PhoneHostSettingsActivity, PhoneHostTrust

### Community 38 - "UacMonitor"
Cohesion: 0.09
Nodes (11): StopBarFold, Open, UacMonitor, LivePrompt, PromptEvent, at, id, phase (+3 more)

### Community 39 - "StopBarFold"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 40 - "server.mjs"
Cohesion: 0.10
Nodes (29): watchWindowsSignInPower(), watchUacAlerts(), type(), DEFAULT_WAIT_MS, makeLongPoll(), wait(), waitMs(), isPhoneRelayPath() (+21 more)

### Community 42 - "PinnedTlsClient.cs"
Cohesion: 0.17
Nodes (3): PrivateServer.Core, PrivateServer.Tests, ViewerAudio

### Community 43 - "desktop.mjs"
Cohesion: 0.05
Nodes (48): SECRET_PATTERNS, SENSITIVE_KEYS, makePairingCode(), startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES (+40 more)

### Community 44 - "IntPtr"
Cohesion: 0.13
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 45 - "link-drive.mjs"
Cohesion: 0.18
Nodes (21): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+13 more)

### Community 47 - "IAudioClient"
Cohesion: 0.21
Nodes (5): WasapiLoopback, IAudioCaptureClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.17
Nodes (3): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback

### Community 52 - "PipeStream"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 53 - "DownloadCheckpoint"
Cohesion: 0.16
Nodes (3): ReconnectProbe, Check, FrozenLaptop

### Community 56 - "AdminPipeClient"
Cohesion: 0.18
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 57 - "makeUacAlerts"
Cohesion: 0.13
Nodes (29): attachHelper(), openLockScreen(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), makeReader(), readFrames() (+21 more)

### Community 59 - "DesktopPower"
Cohesion: 0.28
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.18
Nodes (5): AudioEndpoints, IMMDeviceCollection, IMMDeviceEnumerator, MMDeviceEnumeratorCom, PolicyConfigCom

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - ".filePage"
Cohesion: 0.07
Nodes (7): Design, GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, RecyclerView.OnScrollListener, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 68 - "DeviceIdentity"
Cohesion: 0.13
Nodes (7): DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - "android.net.Uri"
Cohesion: 0.14
Nodes (4): Transfers, Paused, Progress, Step

### Community 74 - "TaskHost"
Cohesion: 0.28
Nodes (6): BasicJobLimits, JobLimits, TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - ".showPrompt"
Cohesion: 0.15
Nodes (6): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll

### Community 79 - "session-service-install-paths.ps1"
Cohesion: 0.40
Nodes (5): Assert-InstalledService(), Assert-SessionDirectory(), Initialize-SessionDirectory(), Invoke-SessionServiceControl(), Set-SessionServiceLabel()

### Community 80 - "makeAudit"
Cohesion: 0.39
Nodes (8): makeAudit(), emit(), finishTransfer(), log(), startTransfer(), transfersSnapshot(), updateTransfer(), scrubValue()

### Community 81 - "UacPoll"
Cohesion: 0.12
Nodes (3): SeekBar.OnSeekBarChangeListener, GestureDetector.SimpleOnGestureListener, View.OnTouchListener

### Community 83 - "IMMDeviceCollection"
Cohesion: 0.24
Nodes (3): TailnetAlerts, ConfirmSign, DecisionReceiver

### Community 85 - "FileThumbnails"
Cohesion: 0.25
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 88 - "Override"
Cohesion: 0.21
Nodes (3): ConfirmAnswer, LaptopPoll.Callbacks, ConnectivityManager.NetworkCallback

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 94 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 127 - ".intent"
Cohesion: 0.25
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 128 - "FastScrollBar"
Cohesion: 0.11
Nodes (5): Hero, FastScrollBar, RecyclerView.OnScrollListener, Callback, LocalFsEntry

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "ClientStoreData"
Cohesion: 0.25
Nodes (8): AppPreferences, DefaultQuality, Language, Role, Theme, ClientStoreData, Preferences, Servers

### Community 139 - "DownloadCheckpoint"
Cohesion: 0.40
Nodes (3): DownloadCheckpoint, Id, Version

### Community 141 - ".onPlayerError"
Cohesion: 0.29
Nodes (3): AppError, InvalidInput, ServerResponse

### Community 144 - "HostBridge.HandleViewerEvent"
Cohesion: 0.08
Nodes (13): DesktopControlEvent, DesktopProtocol, DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor (+5 more)

### Community 146 - "android.os.Bundle"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 148 - "fixture"
Cohesion: 0.33
Nodes (10): exec, findFfmpeg(), isFile(), makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode() (+2 more)

### Community 153 - "android.net.Network"
Cohesion: 0.33
Nodes (4): IMMDevice, IPropertyStore, PropertyKey, PropVariant

## Knowledge Gaps
- **115 isolated node(s):** `LOCKED`, `OPEN_ONLY`, `BUTTONS`, `PICTURE`, `RFC-3279` (+110 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 538 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **93 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `HostBridge` connect `HostBridge` to `DeviceIdentity`, `JSONObject`, `PinnedTlsClient.cs`, `MainWindow`, `HostBridge.HandleViewerEvent`, `DllImport`, `Program`, `MainWindow.xaml.cs`, `DesktopHost`, `AdminPipeClient`, `PinnedTlsClient`?**
  _High betweenness centrality (0.110) - this node is a cross-community bridge._
- **What connects `LOCKED`, `OPEN_ONLY`, `BUTTONS` to the rest of the system?**
  _115 weakly-connected nodes found - possible missing edges._
- **Should `system_io` be split into smaller, more focused modules?**
  _Cohesion score 0.12477718360071301 - nodes in this community are weakly interconnected._
- **Why does `ViewerWindowInput` connect `DllImport` to `DeviceIdentity`, `HostBridge`, `IntPtr`, `MainWindow`, `MainWindow.xaml.cs`, `PinnedTlsClient`?**
  _High betweenness centrality (0.079) - this node is a cross-community bridge._
- **Should `MediaPlaybackActivity` be split into smaller, more focused modules?**
  _Cohesion score 0.14772727272727273 - nodes in this community are weakly interconnected._
- **Why does `PinnedTlsClient` connect `PinnedTlsClient` to `HostBridge`, `DeviceIdentity`, `MediaPlaybackActivity.java`, `PinnedTlsClient.cs`, `MainWindow`, `HostBridge.HandleViewerEvent`, `Program`, `AdminPipeClient`?**
  _High betweenness centrality (0.071) - this node is a cross-community bridge._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.07067307692307692 - nodes in this community are weakly interconnected._