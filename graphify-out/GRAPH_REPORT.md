# Graph Report - Private Remote Control - GitHub  (2026-12-24)

## Corpus Check
- 139 files · ~180,952 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 25 file(s) not represented in the graph (top: .xml 9, .cmd 4, (none) 3)

## Summary
- 2822 nodes · 8113 edges · 136 communities (54 shown, 82 thin omitted)
- Extraction: 94% EXTRACTED · 6% INFERRED · 0% AMBIGUOUS · INFERRED: 488 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `d8856cb0`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- system_io
- desktop.mjs
- DeviceAuth
- DllImport
- HostBridge
- android.content.Intent
- app.js
- android.graphics.Canvas
- MediaPlaybackActivity.java
- StopBarWindow
- Native
- FileListAdapter
- UacAlerts.java
- failure
- MainWindow
- AppSettings
- DesktopActivity
- PhoneHostProjection
- makeFiles
- MainActivity
- ScreenView
- Task
- DesktopHost
- IntPtr
- SharedPreview.java
- MediaPlaybackActivity
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- RemoteDesktopSession
- MediaPlaybackService
- makeAuth
- org.json.JSONObject
- JSONObject
- PhoneHostService
- UacMonitor
- .effectivePosition
- server.mjs
- ViewerClipboard
- PinnedTlsClient.cs
- admin.mjs
- UacPrompt
- link-drive.mjs
- LibFreeRDP
- IAudioClient
- Remote
- .toast
- android.content.Context
- Override
- .settings
- HostBridge.RunViewerTransferAsync
- .showHud
- AdminPipeClient
- makeUacAlerts
- DesktopPower
- AudioEndpoints
- UacAlerts
- RdpSession
- Callbacks
- SavedServerEntry
- Override
- GestureProbe
- DeviceIdentity
- PhoneRelayClient
- DesktopResume
- PhoneMic
- FastScrollBar
- IPolicyConfig
- TaskHost
- DesktopPointer
- PhoneHostFramesTest
- package.json
- session-service-install-paths.ps1
- makeAudit
- ChatBanner
- Override
- IMMDeviceEnumerator
- android.view.View
- MediaQueue
- MainWindow.xaml.cs
- PrivateServer.App.csproj
- DpapiNative
- IPropertyStore
- TwoFinger
- Design
- TextWatcher
- enable-windows-sign-in.ps1
- fixture.mjs
- IMMDevice
- ConsoleUser
- RelayMode
- qr.js
- FileThumbnails
- IAudioClient
- StartupManager.QueryStatus
- ServerStore.cs
- PointerMode
- PointerWindow.SetProcessDpiAwarenessContext
- WindowsPointerMath

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 138 edges
2. `DesktopActivity` - 124 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 97 edges
5. `HostBridge` - 82 edges
6. `SessionService` - 73 edges
7. `ScreenView` - 51 edges
8. `LibFreeRDP` - 50 edges
9. `Remote` - 50 edges
10. `makeDesktop()` - 49 edges

## Surprising Connections (you probably didn't know these)
- `decideApproval()` --calls--> `failure()`  [EXTRACTED]
  desktop/desktop.mjs → files.mjs
- `pingStream()` --calls--> `failure()`  [EXTRACTED]
  desktop/desktop.mjs → files.mjs
- `startScheduledServer()` --calls--> `protectPath()`  [EXTRACTED]
  desktop/boot-server.mjs → audit.mjs
- `cleanEvents()` --calls--> `failure()`  [EXTRACTED]
  desktop/desktop.mjs → files.mjs
- `setup()` --calls--> `makeDesktop()`  [EXTRACTED]
  test/desktop-session-host.test.mjs → desktop/desktop.mjs

## Import Cycles
- None detected.

## Communities (136 total, 82 thin omitted)

### Community 1 - "desktop.mjs"
Cohesion: 0.05
Nodes (47): SECRET_PATTERNS, SENSITIVE_KEYS, makePairingCode(), startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES (+39 more)

### Community 2 - "DeviceAuth"
Cohesion: 0.06
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 3 - "DllImport"
Cohesion: 0.09
Nodes (4): SessionService, ActiveConsoleSession, Request, SecurityAttributes

### Community 4 - "HostBridge"
Cohesion: 0.13
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "android.content.Intent"
Cohesion: 0.09
Nodes (4): LocalizedActivity, TailnetAlerts, ConfirmSign, ConfirmAnswer

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 9 - "StopBarWindow"
Cohesion: 0.09
Nodes (15): CollapseButton, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText, ViewOnlyButton (+7 more)

### Community 10 - "Native"
Cohesion: 0.09
Nodes (6): Native, Input, InputValue, KeyboardInput, MouseInput, TextFocus

### Community 11 - "FileListAdapter"
Cohesion: 0.12
Nodes (3): FileListAdapter, DiffUtil.Callback, Listener

### Community 12 - "UacAlerts.java"
Cohesion: 0.04
Nodes (3): PhoneViewer, DecisionReceiver, AnswerReceiver

### Community 13 - "failure"
Cohesion: 0.12
Nodes (38): execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet(), control() (+30 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (11): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, ClientStoreData (+3 more)

### Community 18 - "makeFiles"
Cohesion: 0.12
Nodes (49): read(), diskCatalog(), allowedKinds, child(), exists(), failure(), inside(), makeFiles() (+41 more)

### Community 21 - "Task"
Cohesion: 0.10
Nodes (3): PcmHeader, BlockAlign, Program

### Community 23 - "IntPtr"
Cohesion: 0.09
Nodes (5): VisitWindow, ProcessInformation, StartupInfo, ViewerWindowInput, HookProc

### Community 25 - "SharedPreview.java"
Cohesion: 0.10
Nodes (3): SharedPreview, Entry, Stream

### Community 28 - "PinnedTlsClient"
Cohesion: 0.08
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.10
Nodes (34): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+26 more)

### Community 31 - "RemoteDesktopSession"
Cohesion: 0.10
Nodes (13): DesktopControlEvent, DesktopProtocol, DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor (+5 more)

### Community 33 - "makeAuth"
Cohesion: 0.17
Nodes (31): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+23 more)

### Community 34 - "org.json.JSONObject"
Cohesion: 0.18
Nodes (5): AppError, InvalidInput, ServerResponse, Transfers, Paused

### Community 37 - "PhoneHostService"
Cohesion: 0.05
Nodes (6): PhoneControlService, PhoneHostService, Capture, Link, PhoneHostProjection.Listener, PhoneHostSettingsActivity

### Community 38 - "UacMonitor"
Cohesion: 0.10
Nodes (9): UacMonitor, LivePrompt, PromptEvent, at, id, phase, seq, session (+1 more)

### Community 40 - "server.mjs"
Cohesion: 0.14
Nodes (22): watchWindowsSignInPower(), watchUacAlerts(), textLimit, type(), deliverables, directory, disposition(), json() (+14 more)

### Community 42 - "PinnedTlsClient.cs"
Cohesion: 0.12
Nodes (4): PrivateServer.Core, PrivateServer.Tests, ViewerAudio, RdpLauncher

### Community 43 - "admin.mjs"
Cohesion: 0.16
Nodes (19): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+11 more)

### Community 44 - "UacPrompt"
Cohesion: 0.14
Nodes (7): UacPrompt, Snapshot, jpeg, program, publisher, window, WindowRect

### Community 45 - "link-drive.mjs"
Cohesion: 0.17
Nodes (22): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+14 more)

### Community 47 - "IAudioClient"
Cohesion: 0.16
Nodes (5): WasapiLoopback, IAudioCaptureClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.11
Nodes (3): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback

### Community 53 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.16
Nodes (9): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+1 more)

### Community 56 - "AdminPipeClient"
Cohesion: 0.15
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 57 - "makeUacAlerts"
Cohesion: 0.14
Nodes (27): attachHelper(), openLockScreen(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), makeReader(), readFrames() (+19 more)

### Community 59 - "DesktopPower"
Cohesion: 0.21
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.19
Nodes (6): AudioEndpoints, IMMDeviceCollection, MMDeviceEnumeratorCom, PolicyConfigCom, PropertyKey, PropVariant

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - "Override"
Cohesion: 0.07
Nodes (6): Section, GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, RecyclerView.OnScrollListener, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>

### Community 68 - "DeviceIdentity"
Cohesion: 0.16
Nodes (7): DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 71 - "PhoneMic"
Cohesion: 0.20
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 72 - "FastScrollBar"
Cohesion: 0.23
Nodes (3): FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 74 - "TaskHost"
Cohesion: 0.16
Nodes (6): BasicJobLimits, JobLimits, TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 79 - "session-service-install-paths.ps1"
Cohesion: 0.40
Nodes (5): Assert-InstalledService(), Assert-SessionDirectory(), Initialize-SessionDirectory(), Invoke-SessionServiceControl(), Set-SessionServiceLabel()

### Community 80 - "makeAudit"
Cohesion: 0.39
Nodes (8): makeAudit(), emit(), finishTransfer(), log(), startTransfer(), transfersSnapshot(), updateTransfer(), scrubValue()

### Community 81 - "ChatBanner"
Cohesion: 0.12
Nodes (8): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.29
Nodes (4): net10.0-windows, Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), Microsoft.NET.Sdk

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 94 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 96 - "ConsoleUser"
Cohesion: 0.40
Nodes (5): ConsoleUser, None, Other, Owner, Unknown

### Community 97 - "RelayMode"
Cohesion: 0.40
Nodes (5): RelayMode, Full, Refused, Secure, SignIn

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 130 - "ServerStore.cs"
Cohesion: 0.33
Nodes (5): AppPreferences, DefaultQuality, Language, Role, Theme

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

## Knowledge Gaps
- **95 isolated node(s):** `TOUCH`, `MOUSE`, `BOTH`, `UNDECIDED`, `PINCH` (+90 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 501 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **82 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `HostBridge` connect `HostBridge` to `DeviceIdentity`, `ViewerClipboard`, `PinnedTlsClient.cs`, `MainWindow`, `IntPtr`, `HostBridge.RunViewerTransferAsync`, `DesktopHost`, `Task`, `AdminPipeClient`, `PinnedTlsClient`, `RemoteDesktopSession`?**
  _High betweenness centrality (0.112) - this node is a cross-community bridge._
- **What connects `TOUCH`, `MOUSE`, `BOTH` to the rest of the system?**
  _95 weakly-connected nodes found - possible missing edges._
- **Should `system_io` be split into smaller, more focused modules?**
  _Cohesion score 0.1349206349206349 - nodes in this community are weakly interconnected._
- **Why does `PinnedTlsClient` connect `PinnedTlsClient` to `HostBridge`, `DeviceIdentity`, `PinnedTlsClient.cs`, `UacAlerts.java`, `MainWindow`, `HostBridge.RunViewerTransferAsync`, `Task`, `AdminPipeClient`, `RemoteDesktopSession`?**
  _High betweenness centrality (0.091) - this node is a cross-community bridge._
- **Should `desktop.mjs` be split into smaller, more focused modules?**
  _Cohesion score 0.05280437756497948 - nodes in this community are weakly interconnected._
- **Why does `ViewerWindowInput` connect `IntPtr` to `HostBridge`, `MainWindow`, `HostBridge.RunViewerTransferAsync`, `MainWindow.xaml.cs`, `AdminPipeClient`?**
  _High betweenness centrality (0.085) - this node is a cross-community bridge._
- **Should `DeviceAuth` be split into smaller, more focused modules?**
  _Cohesion score 0.05727605727605728 - nodes in this community are weakly interconnected._