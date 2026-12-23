# Graph Report - Private Remote Control - GitHub  (2026-12-24)

## Corpus Check
- 139 files · ~181,265 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 25 file(s) not represented in the graph (top: .xml 9, .cmd 4, (none) 3)

## Summary
- 2824 nodes · 8124 edges · 144 communities (55 shown, 89 thin omitted)
- Extraction: 94% EXTRACTED · 6% INFERRED · 0% AMBIGUOUS · INFERRED: 496 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `574bd443`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- desktop.mjs
- DeviceAuth
- DllImport
- HostBridge
- android.content.Intent
- app.js
- Override
- MediaPlaybackActivity.java
- Window
- Native
- FileListAdapter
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
- DllImport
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
- IntPtr
- link-drive.mjs
- LibFreeRDP
- IAudioClient
- Remote
- .toast
- DesktopKeys
- Override
- .settings
- HostBridge.RunViewerTransferAsync
- .showHud
- AdminPipeClient
- makeUacAlerts
- DesktopPower
- AudioEndpoints
- RdpSession
- Callbacks
- SavedServerEntry
- Override
- GestureProbe
- DeviceIdentity
- PhoneRelayClient
- DesktopResume
- PhoneMic
- android.view.View
- IPolicyConfig
- TaskHost
- DesktopPointer
- PhoneHostFramesTest
- package.json
- session-service-install-paths.ps1
- makeAudit
- android.graphics.Bitmap
- Override
- IMMDeviceEnumerator
- Response
- media.mjs
- MainWindow.xaml.cs
- PrivateServer.App.csproj
- DpapiNative
- IPropertyStore
- TwoFinger
- StopBarWindow
- TextWatcher
- enable-windows-sign-in.ps1
- fixture.mjs
- IMMDevice
- ConsoleUser
- RelayMode
- qr.js
- FileThumbnails
- IAudioClient
- android.graphics.Canvas
- StartupManager.QueryStatus
- ServerStore.cs
- PointerMode
- PointerWindow.SetProcessDpiAwarenessContext
- WindowsPointerMath
- measure-desktop-pointer.mjs
- Design
- system_io
- MediaQueue
- android.app.Instrumentation
- TextFocus
- RootBorder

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
- `makeUacAlerts()` --calls--> `failure()`  [EXTRACTED]
  desktop/uac-alerts.mjs → files.mjs
- `serve()` --calls--> `makeUacAlerts()`  [EXTRACTED]
  server.mjs → desktop/uac-alerts.mjs
- `read()` --calls--> `failure()`  [EXTRACTED]
  desktop/uac-alerts.mjs → files.mjs
- `read()` --calls--> `resolve()`  [EXTRACTED]
  desktop/uac-alerts.mjs → files.mjs
- `requirePrompt()` --calls--> `failure()`  [EXTRACTED]
  desktop/uac-alerts.mjs → files.mjs

## Import Cycles
- None detected.

## Communities (144 total, 89 thin omitted)

### Community 1 - "desktop.mjs"
Cohesion: 0.08
Nodes (33): SECRET_PATTERNS, SENSITIVE_KEYS, startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES (+25 more)

### Community 2 - "DeviceAuth"
Cohesion: 0.06
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 3 - "DllImport"
Cohesion: 0.08
Nodes (4): SessionService, ActiveConsoleSession, Request, SecurityAttributes

### Community 4 - "HostBridge"
Cohesion: 0.11
Nodes (8): Identity, HostBridge, CanCaptureViewerKeys, Ui, ViewerTransfer, Download, Id, Progress

### Community 5 - "android.content.Intent"
Cohesion: 0.07
Nodes (7): PhoneHostTrust, TailnetAlerts, ConfirmSign, DecisionReceiver, UacAlerts, AnswerReceiver, ConfirmAnswer

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 7 - "Override"
Cohesion: 0.10
Nodes (4): FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 9 - "Window"
Cohesion: 0.14
Nodes (12): CollapseButton, InfoPanel, StatusDot, StopButton, SubtitleText, TitleText, ViewOnlyButton, Window (+4 more)

### Community 10 - "Native"
Cohesion: 0.10
Nodes (6): Native, Input, InputValue, KeyboardInput, MouseInput, VisitWindow

### Community 11 - "FileListAdapter"
Cohesion: 0.09
Nodes (5): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener

### Community 13 - "failure"
Cohesion: 0.11
Nodes (47): execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet(), control() (+39 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (11): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, ClientStoreData (+3 more)

### Community 18 - "makeFiles"
Cohesion: 0.12
Nodes (42): allowedKinds, child(), chunkSize, exists(), inside(), makeFiles(), cacheGet(), cacheSet() (+34 more)

### Community 21 - "Task"
Cohesion: 0.08
Nodes (6): DesktopControlEvent, DesktopProtocol, PcmHeader, BlockAlign, RdpLauncher, Program

### Community 22 - "DesktopHost"
Cohesion: 0.07
Nodes (9): DesktopHost, ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams (+1 more)

### Community 25 - "SharedPreview.java"
Cohesion: 0.10
Nodes (3): SharedPreview, Entry, Stream

### Community 28 - "PinnedTlsClient"
Cohesion: 0.07
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.20
Nodes (25): makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate(), log(), openViewer() (+17 more)

### Community 31 - "RemoteDesktopSession"
Cohesion: 0.13
Nodes (11): DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly, Quality (+3 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (34): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+26 more)

### Community 34 - "org.json.JSONObject"
Cohesion: 0.16
Nodes (5): AppError, InvalidInput, ServerResponse, Transfers, Paused

### Community 37 - "PhoneHostService"
Cohesion: 0.06
Nodes (6): PhoneControlService, PhoneHostService, Capture, Link, PhoneHostProjection.Listener, PhoneHostSettingsActivity

### Community 38 - "UacMonitor"
Cohesion: 0.12
Nodes (9): UacMonitor, LivePrompt, PromptEvent, at, id, phase, seq, session (+1 more)

### Community 40 - "server.mjs"
Cohesion: 0.08
Nodes (30): watchWindowsSignInPower(), watchUacAlerts(), type(), boundedSize(), isPhoneRelayPath(), MAX_PHONE_FRAME, readDecisionBody(), readPacket() (+22 more)

### Community 42 - "PinnedTlsClient.cs"
Cohesion: 0.14
Nodes (3): PrivateServer.Core, PrivateServer.Tests, ViewerAudio

### Community 43 - "admin.mjs"
Cohesion: 0.16
Nodes (19): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+11 more)

### Community 44 - "IntPtr"
Cohesion: 0.08
Nodes (10): ProcessInformation, UacPrompt, Snapshot, jpeg, program, publisher, window, WindowRect (+2 more)

### Community 45 - "link-drive.mjs"
Cohesion: 0.18
Nodes (21): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+13 more)

### Community 47 - "IAudioClient"
Cohesion: 0.23
Nodes (5): WasapiLoopback, IAudioCaptureClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.11
Nodes (3): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback

### Community 53 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.23
Nodes (5): ClientTransferProgress, DownloadCheckpoint, Id, Version, FileTransferClient

### Community 56 - "AdminPipeClient"
Cohesion: 0.21
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 57 - "makeUacAlerts"
Cohesion: 0.19
Nodes (19): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+11 more)

### Community 59 - "DesktopPower"
Cohesion: 0.21
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.20
Nodes (6): AudioEndpoints, IMMDeviceCollection, MMDeviceEnumeratorCom, PolicyConfigCom, PropertyKey, PropVariant

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - "Override"
Cohesion: 0.13
Nodes (3): Section, GridLayoutManager.SpanSizeLookup, RecyclerView.OnScrollListener

### Community 68 - "DeviceIdentity"
Cohesion: 0.14
Nodes (7): DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 71 - "PhoneMic"
Cohesion: 0.20
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 72 - "android.view.View"
Cohesion: 0.22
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

### Community 85 - "media.mjs"
Cohesion: 0.21
Nodes (10): exec, findFfmpeg(), isFile(), exec, makeTailnetLock(), refresh(), sign(), watch() (+2 more)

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
Cohesion: 0.18
Nodes (5): AppPreferences, DefaultQuality, Language, Role, Theme

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 136 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

## Knowledge Gaps
- **95 isolated node(s):** `DefaultQuality`, `Language`, `Role`, `Theme`, `BOTH` (+90 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 502 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **89 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ViewerWindowInput` connect `IntPtr` to `HostBridge`, `DeviceIdentity`, `MainWindow`, `HostBridge.RunViewerTransferAsync`, `MainWindow.xaml.cs`?**
  _High betweenness centrality (0.114) - this node is a cross-community bridge._
- **What connects `DefaultQuality`, `Language`, `Role` to the rest of the system?**
  _95 weakly-connected nodes found - possible missing edges._
- **Should `desktop.mjs` be split into smaller, more focused modules?**
  _Cohesion score 0.0764423076923077 - nodes in this community are weakly interconnected._
- **Why does `HostBridge` connect `HostBridge` to `DeviceIdentity`, `ViewerClipboard`, `PinnedTlsClient.cs`, `IntPtr`, `MainWindow`, `HostBridge.RunViewerTransferAsync`, `DesktopHost`, `Task`, `AdminPipeClient`, `PinnedTlsClient`, `RemoteDesktopSession`?**
  _High betweenness centrality (0.101) - this node is a cross-community bridge._
- **Should `DeviceAuth` be split into smaller, more focused modules?**
  _Cohesion score 0.05555555555555555 - nodes in this community are weakly interconnected._
- **Why does `PinnedTlsClient` connect `PinnedTlsClient` to `HostBridge`, `DeviceIdentity`, `MediaPlaybackActivity.java`, `ViewerClipboard`, `PinnedTlsClient.cs`, `MainWindow`, `HostBridge.RunViewerTransferAsync`, `Task`, `AdminPipeClient`, `RemoteDesktopSession`?**
  _High betweenness centrality (0.081) - this node is a cross-community bridge._
- **Should `DllImport` be split into smaller, more focused modules?**
  _Cohesion score 0.08022598870056497 - nodes in this community are weakly interconnected._