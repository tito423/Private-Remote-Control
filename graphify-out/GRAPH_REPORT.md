# Graph Report - Private Remote Control - GitHub  (2026-12-24)

## Corpus Check
- 152 files · ~194,495 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 28 file(s) not represented in the graph (top: .xml 12, .cmd 4, (none) 3)

## Summary
- 3221 nodes · 9514 edges · 153 communities (64 shown, 89 thin omitted)
- Extraction: 94% EXTRACTED · 6% INFERRED · 0% AMBIGUOUS · INFERRED: 595 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `a824d997`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- system_io
- DeviceAuth
- DllImport
- HostBridge
- UacAlerts
- app.js
- Indicator
- StopBarWindow
- Native
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- admin.mjs
- makeFiles
- AppLock
- ScreenView
- Task
- DesktopHost
- ViewerWindowInput
- AppLockActivity
- SharedPreview.java
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- Action
- MediaPlaybackService
- makeAuth
- Transfers
- .beginStream
- JSONObject
- PhoneHostService
- UacMonitor
- TransferProbe
- server.mjs
- ViewerClipboard
- PinnedTlsClient.cs
- desktop.mjs
- UacPrompt
- link-drive.mjs
- LibFreeRDP
- IAudioClient
- Remote
- PhoneControlService
- GestureProbe
- Override
- PipeStream
- DownloadCheckpoint
- DesktopActivity
- Override
- AdminPipeClient
- makeUacAlerts
- .toast
- DesktopPower
- AudioEndpoints
- LocalizedActivity
- RdpSession
- Callbacks
- SavedServerEntry
- .filePage
- GestureProbe
- DeviceIdentity
- Override
- DesktopResume
- org.json.JSONObject
- PointerProbe.java
- DllImport
- DesktopPointer
- package.json
- .showPrompt
- session-service-install-paths.ps1
- makeAudit
- .effectivePosition
- TailnetAlerts
- DesktopActivity.java
- PhoneMic
- MainWindow.xaml.cs
- PrivateServer.App.csproj
- android.content.Context
- TwoFinger
- MainActivity
- java.net.HttpURLConnection
- enable-windows-sign-in.ps1
- fixture.mjs
- FastScrollBar
- DpapiNative
- qr.js
- PatternView
- FileThumbnails
- .intent
- android.view.View
- StartupManager.QueryStatus
- .share
- PointerMode
- PhoneHostTrust
- WindowsPointerMath
- ServerStore.cs
- MediaPlaybackActivity
- PointerWindow.SetProcessDpiAwarenessContext
- .dp
- PhoneHostFramesTest
- PhoneStorage
- .retrying
- ItemHolder
- measure-desktop-pointer.mjs
- .showControls
- fixture
- MediaQueue
- makeMedia
- .ask
- Response
- android.net.Network

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 157 edges
2. `DesktopActivity` - 130 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 97 edges
5. `HostBridge` - 82 edges
6. `SessionService` - 74 edges
7. `Transfers` - 54 edges
8. `ScreenView` - 51 edges
9. `LibFreeRDP` - 50 edges
10. `Remote` - 49 edges

## Surprising Connections (you probably didn't know these)
- `cleanEvents()` --calls--> `failure()`  [EXTRACTED]
  desktop/desktop.mjs → files.mjs
- `makeDesktop()` --calls--> `protectPath()`  [EXTRACTED]
  desktop/desktop.mjs → audit.mjs
- `makeDesktop()` --calls--> `makeAuth()`  [EXTRACTED]
  desktop/desktop.mjs → auth.mjs
- `serve()` --calls--> `makeDesktop()`  [EXTRACTED]
  server.mjs → desktop/desktop.mjs
- `setup()` --calls--> `makeDesktop()`  [EXTRACTED]
  test/desktop-session-host.test.mjs → desktop/desktop.mjs

## Import Cycles
- None detected.

## Communities (153 total, 89 thin omitted)

### Community 2 - "DeviceAuth"
Cohesion: 0.07
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 3 - "DllImport"
Cohesion: 0.07
Nodes (14): SessionService, ActiveConsoleSession, ConsoleUser, None, Other, Owner, Unknown, RelayMode (+6 more)

### Community 4 - "HostBridge"
Cohesion: 0.11
Nodes (8): Identity, HostBridge, CanCaptureViewerKeys, Ui, ViewerTransfer, Download, Id, Progress

### Community 5 - "UacAlerts"
Cohesion: 0.13
Nodes (5): ConfirmSign, UacAlerts, AnswerReceiver, ConfirmAnswer, RestartReceiver

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 7 - "Indicator"
Cohesion: 0.10
Nodes (8): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation

### Community 9 - "StopBarWindow"
Cohesion: 0.09
Nodes (15): FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText, ViewOnlyButton (+7 more)

### Community 10 - "Native"
Cohesion: 0.10
Nodes (6): Native, Input, InputValue, KeyboardInput, MouseInput, VisitWindow

### Community 11 - "FileListAdapter"
Cohesion: 0.10
Nodes (3): FileListAdapter, DiffUtil.Callback, Listener

### Community 13 - "failure"
Cohesion: 0.14
Nodes (38): execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet(), control() (+30 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (8): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, WebView2

### Community 15 - "AppSettings"
Cohesion: 0.09
Nodes (3): AppSettings, Laptop, TailscaleApp

### Community 17 - "admin.mjs"
Cohesion: 0.18
Nodes (18): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+10 more)

### Community 18 - "makeFiles"
Cohesion: 0.15
Nodes (37): child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir(), deleteTrashEntry() (+29 more)

### Community 19 - "AppLock"
Cohesion: 0.16
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 21 - "Task"
Cohesion: 0.11
Nodes (3): PcmHeader, BlockAlign, Program

### Community 24 - "AppLockActivity"
Cohesion: 0.13
Nodes (3): AppLockActivity, BiometricPrompt.AuthenticationCallback, Task

### Community 25 - "SharedPreview.java"
Cohesion: 0.16
Nodes (3): SharedPreview, Entry, Stream

### Community 28 - "PinnedTlsClient"
Cohesion: 0.08
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.15
Nodes (24): boundedSize(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate(), log() (+16 more)

### Community 31 - "Action"
Cohesion: 0.14
Nodes (6): DesktopControlEvent, DesktopProtocol, ClientTransferProgress, FileTransferClient, LocalFsEntry, DesktopFrameEvent

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (34): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+26 more)

### Community 36 - "JSONObject"
Cohesion: 0.15
Nodes (3): FileListAdapter.Listener, Get, Use

### Community 38 - "UacMonitor"
Cohesion: 0.09
Nodes (11): StopBarFold, Open, UacMonitor, LivePrompt, PromptEvent, at, id, phase (+3 more)

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 40 - "server.mjs"
Cohesion: 0.13
Nodes (23): watchWindowsSignInPower(), watchUacAlerts(), textLimit, type(), isPhoneRelayPath(), deliverables, directory, disposition() (+15 more)

### Community 41 - "ViewerClipboard"
Cohesion: 0.09
Nodes (12): ViewerClipboard, DesktopClipboard, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly (+4 more)

### Community 42 - "PinnedTlsClient.cs"
Cohesion: 0.16
Nodes (3): PrivateServer.Core, PrivateServer.Tests, RdpLauncher

### Community 43 - "desktop.mjs"
Cohesion: 0.06
Nodes (44): execute, SECRET_PATTERNS, SENSITIVE_KEYS, startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES (+36 more)

### Community 44 - "UacPrompt"
Cohesion: 0.12
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 45 - "link-drive.mjs"
Cohesion: 0.17
Nodes (21): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+13 more)

### Community 47 - "IAudioClient"
Cohesion: 0.12
Nodes (6): WasapiLoopback, IAudioCaptureClient, IAudioClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.14
Nodes (3): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback

### Community 52 - "PipeStream"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 53 - "DownloadCheckpoint"
Cohesion: 0.40
Nodes (3): DownloadCheckpoint, Id, Version

### Community 55 - "Override"
Cohesion: 0.10
Nodes (5): GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 56 - "AdminPipeClient"
Cohesion: 0.16
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 57 - "makeUacAlerts"
Cohesion: 0.13
Nodes (29): attachHelper(), openLockScreen(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), makeReader(), readFrames() (+21 more)

### Community 59 - "DesktopPower"
Cohesion: 0.28
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.08
Nodes (10): AudioEndpoints, IMMDevice, IMMDeviceCollection, IMMDeviceEnumerator, IPolicyConfig, IPropertyStore, MMDeviceEnumeratorCom, PolicyConfigCom (+2 more)

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - ".filePage"
Cohesion: 0.13
Nodes (3): Section, RecyclerView.OnScrollListener, TextWatcher

### Community 66 - "GestureProbe"
Cohesion: 0.05
Nodes (4): AppLockProbe, Check, UacAlertProbe, Check

### Community 68 - "DeviceIdentity"
Cohesion: 0.14
Nodes (7): DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 74 - "DllImport"
Cohesion: 0.11
Nodes (8): BasicJobLimits, JobLimits, ProcessInformation, StartupInfo, TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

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

### Community 85 - "PhoneMic"
Cohesion: 0.25
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 94 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 95 - "FastScrollBar"
Cohesion: 0.23
Nodes (3): FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 127 - ".intent"
Cohesion: 0.25
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 128 - "android.view.View"
Cohesion: 0.14
Nodes (3): Design, Hero, Icon

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 134 - "ServerStore.cs"
Cohesion: 0.25
Nodes (8): AppPreferences, DefaultQuality, Language, Role, Theme, ClientStoreData, Preferences, Servers

### Community 141 - ".retrying"
Cohesion: 0.18
Nodes (4): AppError, InvalidInput, ServerResponse, Step

### Community 143 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 146 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 148 - "makeMedia"
Cohesion: 0.52
Nodes (7): makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode(), thumbnail(), withThumbSlot()

## Knowledge Gaps
- **115 isolated node(s):** `TOUCH`, `MOUSE`, `BOTH`, `UNDECIDED`, `PINCH` (+110 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 531 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **89 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `HostBridge` connect `HostBridge` to `DeviceIdentity`, `ViewerClipboard`, `PinnedTlsClient.cs`, `MainWindow`, `HostBridge.HandleViewerEvent`, `UacAlerts.java`, `ViewerWindowInput`, `Task`, `DesktopHost`, `MainWindow.xaml.cs`, `AdminPipeClient`, `PinnedTlsClient`, `Action`?**
  _High betweenness centrality (0.091) - this node is a cross-community bridge._
- **What connects `TOUCH`, `MOUSE`, `BOTH` to the rest of the system?**
  _115 weakly-connected nodes found - possible missing edges._
- **Should `system_io` be split into smaller, more focused modules?**
  _Cohesion score 0.1350806451612903 - nodes in this community are weakly interconnected._
- **Why does `MainActivity` connect `MainActivity` to `.filePage`, `GestureProbe`, `JSONObject`, `FileThumbnails`, `FileListAdapter`, `AppSettings`, `Remote`, `AppLock`, `.ask`, `Override`, `SharedPreview.java`, `.filePage`, `.intent`, `LocalizedActivity`, `FastScrollBar`?**
  _High betweenness centrality (0.079) - this node is a cross-community bridge._
- **Should `DeviceAuth` be split into smaller, more focused modules?**
  _Cohesion score 0.06713286713286713 - nodes in this community are weakly interconnected._
- **Why does `PinnedTlsClient` connect `PinnedTlsClient` to `HostBridge`, `DeviceIdentity`, `MediaPlaybackActivity.java`, `ViewerClipboard`, `PinnedTlsClient.cs`, `MainWindow`, `HostBridge.HandleViewerEvent`, `Task`, `AdminPipeClient`, `Action`?**
  _High betweenness centrality (0.068) - this node is a cross-community bridge._
- **Should `DllImport` be split into smaller, more focused modules?**
  _Cohesion score 0.07270865335381464 - nodes in this community are weakly interconnected._