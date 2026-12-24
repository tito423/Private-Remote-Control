# Graph Report - Private Remote Control - GitHub  (2026-12-24)

## Corpus Check
- 148 files · ~187,880 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 27 file(s) not represented in the graph (top: .xml 11, .cmd 4, (none) 3)

## Summary
- 3044 nodes · 8776 edges · 152 communities (63 shown, 89 thin omitted)
- Extraction: 94% EXTRACTED · 6% INFERRED · 0% AMBIGUOUS · INFERRED: 517 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `61d73acc`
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
- StopBarWindow
- Native
- FileListAdapter
- failure
- MainWindow
- AppSettings
- PhoneHostProjection
- makeFiles
- MainActivity
- ScreenView
- Task
- DesktopHost
- IntPtr
- AppLockActivity
- SharedPreview.java
- MediaPlaybackActivity
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- RemoteDesktopSession
- MediaPlaybackService
- makeAuth
- org.json.JSONObject
- .beginStream
- JSONObject
- PhoneHostService
- UacMonitor
- .effectivePosition
- server.mjs
- ViewerClipboard
- PinnedTlsClient.cs
- ref_node_path
- UacPrompt
- link-drive.mjs
- LibFreeRDP
- IAudioClient
- Remote
- PhoneControlService
- android.content.Context
- Override
- PipeStream
- HostBridge.RunViewerTransferAsync
- DesktopActivity
- .showHud
- AdminPipeClient
- makeUacAlerts
- AppLock
- DesktopPower
- AudioEndpoints
- fixture
- RdpSession
- Callbacks
- SavedServerEntry
- .filePage
- GestureProbe
- DeviceIdentity
- Override
- DesktopResume
- AppLockProbe
- IPolicyConfig
- TaskHost
- DesktopPointer
- package.json
- session-service-install-paths.ps1
- makeAudit
- UacAlerts.java
- IMMDeviceEnumerator
- media.mjs
- MainWindow.xaml.cs
- PrivateServer.App.csproj
- DpapiNative
- IPropertyStore
- TwoFinger
- .toast
- java.net.HttpURLConnection
- enable-windows-sign-in.ps1
- fixture.mjs
- IMMDevice
- TailnetAlerts
- ConsoleUser
- qr.js
- PatternView
- LocalizedActivity
- IAudioClient
- android.view.View
- StartupManager.QueryStatus
- ClientStoreData
- PointerMode
- PointerWindow.SetProcessDpiAwarenessContext
- WindowsPointerMath
- UacAlerts
- .dp
- PhoneHostFramesTest
- .intent
- security.test.mjs
- FastScrollBar
- measure-desktop-pointer.mjs
- android.os.Bundle
- Override
- PhoneHostTrust
- .ask

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 141 edges
2. `DesktopActivity` - 124 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 97 edges
5. `HostBridge` - 82 edges
6. `SessionService` - 74 edges
7. `ScreenView` - 51 edges
8. `LibFreeRDP` - 50 edges
9. `Remote` - 50 edges
10. `makeDesktop()` - 49 edges

## Surprising Connections (you probably didn't know these)
- `cleanEvents()` --calls--> `failure()`  [EXTRACTED]
  desktop/desktop.mjs → files.mjs
- `setup()` --calls--> `makeDesktop()`  [EXTRACTED]
  test/desktop-session-host.test.mjs → desktop/desktop.mjs
- `setupServer()` --calls--> `serve()`  [EXTRACTED]
  test/remote-parity.test.mjs → server.mjs
- `startStrictServer()` --calls--> `serve()`  [EXTRACTED]
  test/security.test.mjs → server.mjs
- `start()` --calls--> `serve()`  [EXTRACTED]
  test/server.test.mjs → server.mjs

## Import Cycles
- None detected.

## Communities (152 total, 89 thin omitted)

### Community 1 - "desktop.mjs"
Cohesion: 0.11
Nodes (24): allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, attachHelper(), openLockScreen(), PNG_SIGNATURE (+16 more)

### Community 2 - "DeviceAuth"
Cohesion: 0.06
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 3 - "DllImport"
Cohesion: 0.09
Nodes (5): SessionService, ActiveConsoleSession, ProcessInformation, Request, SecurityAttributes

### Community 4 - "HostBridge"
Cohesion: 0.14
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "android.content.Intent"
Cohesion: 0.12
Nodes (5): ConfirmSign, DecisionReceiver, AnswerReceiver, ConfirmAnswer, RestartReceiver

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 9 - "StopBarWindow"
Cohesion: 0.09
Nodes (15): CollapseButton, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText, ViewOnlyButton (+7 more)

### Community 10 - "Native"
Cohesion: 0.09
Nodes (7): Native, Input, InputValue, KeyboardInput, MouseInput, VisitWindow, TextFocus

### Community 11 - "FileListAdapter"
Cohesion: 0.07
Nodes (7): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails, LruCache<String, Bitmap>

### Community 13 - "failure"
Cohesion: 0.14
Nodes (38): execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet(), control() (+30 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (8): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, WebView2

### Community 15 - "AppSettings"
Cohesion: 0.15
Nodes (3): AppSettings, Laptop, TailscaleApp

### Community 18 - "makeFiles"
Cohesion: 0.13
Nodes (41): allowedKinds, child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir() (+33 more)

### Community 19 - "MainActivity"
Cohesion: 0.08
Nodes (4): FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 21 - "Task"
Cohesion: 0.09
Nodes (4): PcmHeader, BlockAlign, RdpLauncher, Program

### Community 22 - "DesktopHost"
Cohesion: 0.08
Nodes (9): DesktopHost, ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams (+1 more)

### Community 23 - "IntPtr"
Cohesion: 0.08
Nodes (9): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps, BasicJobLimits, JobLimits, StartupInfo, ViewerWindowInput (+1 more)

### Community 24 - "AppLockActivity"
Cohesion: 0.15
Nodes (3): AppLockActivity, BiometricPrompt.AuthenticationCallback, Task

### Community 25 - "SharedPreview.java"
Cohesion: 0.16
Nodes (3): SharedPreview, Entry, Stream

### Community 28 - "PinnedTlsClient"
Cohesion: 0.10
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.12
Nodes (25): boundedSize(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate(), log() (+17 more)

### Community 31 - "RemoteDesktopSession"
Cohesion: 0.08
Nodes (13): DesktopControlEvent, DesktopProtocol, DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor (+5 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (34): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+26 more)

### Community 34 - "org.json.JSONObject"
Cohesion: 0.14
Nodes (6): AppError, InvalidInput, ServerResponse, MediaQueue, Transfers, Paused

### Community 37 - "PhoneHostService"
Cohesion: 0.19
Nodes (3): PhoneHostService, Capture, Link

### Community 38 - "UacMonitor"
Cohesion: 0.13
Nodes (8): UacMonitor, LivePrompt, PromptEvent, at, id, phase, seq, session

### Community 40 - "server.mjs"
Cohesion: 0.14
Nodes (22): watchWindowsSignInPower(), watchUacAlerts(), type(), isPhoneRelayPath(), deliverables, directory, disposition(), json() (+14 more)

### Community 43 - "ref_node_path"
Cohesion: 0.08
Nodes (29): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+21 more)

### Community 44 - "UacPrompt"
Cohesion: 0.11
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 45 - "link-drive.mjs"
Cohesion: 0.13
Nodes (24): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+16 more)

### Community 47 - "IAudioClient"
Cohesion: 0.16
Nodes (5): WasapiLoopback, IAudioCaptureClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.12
Nodes (3): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback

### Community 52 - "PipeStream"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 53 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.14
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 56 - "AdminPipeClient"
Cohesion: 0.15
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 57 - "makeUacAlerts"
Cohesion: 0.19
Nodes (19): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+11 more)

### Community 58 - "AppLock"
Cohesion: 0.19
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 59 - "DesktopPower"
Cohesion: 0.21
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.19
Nodes (6): AudioEndpoints, IMMDeviceCollection, MMDeviceEnumeratorCom, PolicyConfigCom, PropertyKey, PropVariant

### Community 61 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - ".filePage"
Cohesion: 0.11
Nodes (4): Section, GridLayoutManager.SpanSizeLookup, RecyclerView.OnScrollListener, TextWatcher

### Community 66 - "GestureProbe"
Cohesion: 0.06
Nodes (4): GestureProbe, Step, UacAlertProbe, Check

### Community 68 - "DeviceIdentity"
Cohesion: 0.13
Nodes (7): DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 74 - "TaskHost"
Cohesion: 0.19
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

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
Cohesion: 0.33
Nodes (10): exec, findFfmpeg(), isFile(), makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode() (+2 more)

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.29
Nodes (4): net10.0-windows, Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), Microsoft.NET.Sdk

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 94 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 97 - "ConsoleUser"
Cohesion: 0.13
Nodes (11): ConsoleUser, None, Other, Owner, Unknown, RelayMode, Full, Refused (+3 more)

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 128 - "android.view.View"
Cohesion: 0.08
Nodes (3): Design, Hero, Icon

### Community 130 - "ClientStoreData"
Cohesion: 0.25
Nodes (8): AppPreferences, DefaultQuality, Language, Role, Theme, ClientStoreData, Preferences, Servers

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 136 - "UacAlerts"
Cohesion: 0.13
Nodes (7): UacAlerts, Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll

### Community 140 - ".intent"
Cohesion: 0.33
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 142 - "security.test.mjs"
Cohesion: 0.20
Nodes (9): state, fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend() (+1 more)

### Community 143 - "FastScrollBar"
Cohesion: 0.26
Nodes (3): FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 144 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

## Knowledge Gaps
- **111 isolated node(s):** `TOUCH`, `MOUSE`, `BOTH`, `UNDECIDED`, `PINCH` (+106 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 531 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **89 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `HostBridge` connect `HostBridge` to `DeviceIdentity`, `ViewerClipboard`, `PinnedTlsClient.cs`, `MainWindow`, `UacAlerts.java`, `HostBridge.RunViewerTransferAsync`, `DesktopHost`, `IntPtr`, `AdminPipeClient`, `PinnedTlsClient`, `RemoteDesktopSession`?**
  _High betweenness centrality (0.098) - this node is a cross-community bridge._
- **What connects `TOUCH`, `MOUSE`, `BOTH` to the rest of the system?**
  _111 weakly-connected nodes found - possible missing edges._
- **Should `system_io` be split into smaller, more focused modules?**
  _Cohesion score 0.14193548387096774 - nodes in this community are weakly interconnected._
- **Why does `ViewerWindowInput` connect `IntPtr` to `HostBridge`, `StopBarWindow`, `MainWindow`, `UacAlerts.java`, `MainWindow.xaml.cs`, `AdminPipeClient`?**
  _High betweenness centrality (0.090) - this node is a cross-community bridge._
- **Should `desktop.mjs` be split into smaller, more focused modules?**
  _Cohesion score 0.10960960960960961 - nodes in this community are weakly interconnected._
- **Why does `PinnedTlsClient` connect `PinnedTlsClient` to `HostBridge`, `PointerProbe.java`, `PinnedTlsClient.cs`, `MainWindow`, `HostBridge.RunViewerTransferAsync`, `Task`, `PinnedTlsClient.ValidateServerCertificate`, `AdminPipeClient`, `RemoteDesktopSession`?**
  _High betweenness centrality (0.070) - this node is a cross-community bridge._
- **Should `DeviceAuth` be split into smaller, more focused modules?**
  _Cohesion score 0.05809979494190021 - nodes in this community are weakly interconnected._