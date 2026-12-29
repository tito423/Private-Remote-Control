# Private Remote Control

[العربي](README.ar.md)

**Support** — [Support the app](https://paypal.me/Tito320).

Private Remote Control lets you browse selected folders, view or control the Windows desktop over your tailnet, and relay screen sharing between paired Android phones. The Windows app manages pairing, device trust, session approval and shared folders.

Both apps offer dark, light and ten colour themes (Classic paper, Night, Sepia, Madinah green, Charcoal, Midnight blue, Gilded emerald, Old parchment, Soft rose, High contrast): **Settings → Appearance** on Android, the theme list in the Windows app's title bar. The background server shows in Task Manager as **Private Remote Control - server**, with its own icon.

## Requirements

- Windows 10 (version 22H2) or Windows 11, x64, for the host, with Microsoft Edge WebView2 Runtime. The Windows remote client requires Windows 11 for TLS 1.3. [Microsoft Schannel protocol support](https://learn.microsoft.com/en-us/windows/win32/secauthn/protocols-in-tls-ssl--schannel-ssp-)
- Tailscale with MagicDNS and HTTPS certificates enabled. The setup ZIP already contains Node.js v24.22.3, so setup needs no download. Setup checks its SHA-256 and the OpenJS signature before installing it for the current user.
- Android 8.0 or later. Connect the Android phone or Windows client to the same tailnet and sign in with the allowed Tailscale identity.

## Install on the host

1. Verify the installer ZIP against the release SHA-256. Extract it, then run `Private Remote Control Setup.exe` (or `Setup.cmd`) in your Windows session.
2. Setup needs [Tailscale](https://tailscale.com/download/windows). If it is missing, Setup opens the download page and continues by itself after you install it and sign in. It also opens the page for MagicDNS and HTTPS certificates when they are off, then prepares the private HTTPS route. The first time, Tailscale may print a link for turning on Serve.
3. Approve the administrator prompt using the signed-in owner's account. Setup installs the server and lock-screen host as LocalSystem services and displays the HTTPS address on first install. Open the Windows app's Server tab to create a pairing code. Run Setup again to update both services and preserve pairing. `Setup.cmd -Legacy` selects scheduled-task mode after any installed server service has been rolled back.

   In Tailscale on the host, enable Run Unattended to allow connections before Windows sign-in. Limit the HTTPS port to the devices that need it. If you use Tailnet Lock, approve the host.
4. In the Windows companion, open the storage page and share the folders you choose. File sharing starts with an empty list. Enable writes only on folders that need them.

For a source checkout, run `desktop/build.ps1` and `scripts/setup.ps1` in PowerShell, then run `npm start` in the repository root. For the Windows companion, build with `windows-app/build-portable.ps1` using the .NET 10 SDK and run its executable with `--project-dir` pointing to the checkout. The portable build also needs the .NET 10 Desktop Runtime. The ZIP installer includes its own .NET runtime.

## Install and pair a client

- **Android.** Verify the release APK SHA-256 and its v2/v3 signature with Android SDK `apksigner`. Install the APK, and open it. If Tailscale is missing, the app offers its Google Play page. Sign in with the same account, then add the server using the HTTPS address on the laptop. Enter the current code.
- **Windows.** Verify the published binary hashes, open the app, and use the Client tab to add the HTTPS address and enter the pairing code.
- Compare the pairing fingerprint on both screens. Open the Server tab to create another code or revoke a device. Each code expires after five minutes and works once.

## Windows sign-in from Android (optional)

On Windows Pro, Enterprise or Education the Android app can also open a full Windows sign-in (RDP with NLA) to the host. Pair the phone first, then run this once in an Administrator PowerShell on the host:

```powershell
powershell -ExecutionPolicy Bypass -File "$env:LOCALAPPDATA\Private Remote Control\app\desktop\enable-windows-sign-in.ps1"
```

It moves RDP to port 33489, allows it only from your own Android devices on the tailnet, blocks every other address, and pins the host's RDP certificate for the app. In the Android app choose **Windows sign-in**. The FreeRDP libraries behind it are listed in [licenses/freerdp-android](licenses/freerdp-android/README.md).

## Security

The Android app has an optional lock: a password, plus a pattern and a fingerprint if you add them. Turn it on under Settings, App lock. It asks again after a minute in the background. If you forget the password, clear the app data and pair the laptop again. The Yes button on a Windows permission alert asks for the phone's own lock, not the app lock.

While the laptop is locked, a Windows permission prompt still alerts the phone, without its picture or buttons. Open the alert, sign in to Windows, then answer.

Node listens on `127.0.0.1`. Use Tailscale Serve inside your tailnet and leave Funnel off. The apps validate the HTTPS certificate and hostname. Pairing pins both the HTTPS leaf certificate’s public key and the server’s application signing key. If the TLS public key changes, create a new code and pair again. Subsequent API calls use a fresh challenge signed with the paired device’s private key. Android uses Android Keystore, and the Windows app protects its device key with Windows DPAPI.

Trusted devices can start an unattended Windows session and control the protected desktop. A paired, untrusted device needs approval on the host for each control session. View-only sessions block input. The host shows a session indicator with Stop and ends live sessions when a device is revoked. The administrator prompt on a trusted phone shows a temporary screenshot, program, and publisher. Approving requires the phone to be securely unlocked and the same prompt to still be open. Prompts and answers are audited. Windows controls whether software Ctrl+Alt+Del is available through its security policy.

To share a phone screen, both phones pair with the same laptop. Turn on screen-sharing requests on the host phone. Open each incoming request and accept the Android screen-sharing prompt on that phone. Enable the optional Accessibility service to relay taps and typing during the session. Tap Stop in the host notification to end sharing.

Shared folders start empty. Drive and disk features start off. For the optional Windows microphone bridge, install VB-CABLE separately. In your laptop audio app, select CABLE Output as the microphone, then enable Phone Mic in the Android control session.

## Build

- Run `node --test` in the repository root.
- For Android, use JDK 17 or later, Android SDK Platform 36 and Build Tools 35.0.0. Run `android/build.ps1` to assemble and sign the APK with a new key for your checkout. Keep the ignored `signing/` folder private and backed up if you plan to update APKs signed with that key.
- Windows builds use .NET 10 SDK and the Windows .NET Framework compiler. Run `dotnet publish windows-app/PrivateServer.App/PrivateServer.App.csproj -c Release -r win-x64 --self-contained true -o release-out/Windows`, then run `installer/build-installer.ps1`.

## Uninstall

Close the Android app and uninstall it in Android Settings. If the host uses the LocalSystem server, first run `app\desktop\uninstall-server-service.ps1 -OwnerSid <owner SID>` from the extracted installer in a PowerShell window elevated as the owner. It restores pairing state to the original location. Then run `Uninstall.cmd` and approve elevation to remove the session host and startup tasks and move the per-user installation to the Recycle Bin. Back up the local config and runtime directory first if you want to retain pairing. Disable the matching Serve HTTPS route in an administrator terminal.

```powershell
tailscale serve --https=10000 off
```

See [third-party notices](THIRD-PARTY-NOTICES.md) for dependencies and [Tailscale Serve documentation](https://tailscale.com/docs/reference/tailscale-cli/serve) for route management.
