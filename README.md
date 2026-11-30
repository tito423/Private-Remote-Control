# Private Server

[العربي](README.ar.md)

Private Server lets you browse selected folders on your Windows PC and view or control its signed-in desktop from Android or another Windows computer on your Tailscale network. The Windows companion manages pairing, device trust, session approval and shared folders.

## Requirements

- Windows 10 (version 22H2) or Windows 11, x64, for the host, with Microsoft Edge WebView2 Runtime. The Windows remote client requires Windows 11 for TLS 1.3. [Microsoft Schannel protocol support](https://learn.microsoft.com/en-us/windows/win32/secauthn/protocols-in-tls-ssl--schannel-ssp-)
- Node.js 22 or newer LTS, Tailscale and access to enable MagicDNS and HTTPS certificates in your tailnet.
- Android 8.0 or later. Connect the Android phone or Windows client to the same tailnet and sign in with the allowed Tailscale identity.

## Install on the host

1. Set your tailnet access rules so only the devices that need the server can reach its HTTPS port. Enable MagicDNS and HTTPS certificates. If you use Tailnet Lock, approve the host in your tailnet before installing.
2. Run this in an Administrator PowerShell on the host to configure private HTTPS. Tailscale Serve obtains and renews the TLS certificate for your node.

   ```powershell
   tailscale serve --bg --https=10000 http://127.0.0.1:4872
   ```

3. Verify the installer ZIP against the release SHA-256. Extract it, then run `Setup.cmd` in your ordinary Windows session. It creates `config.local.json`, generates this installation’s server identity, and installs per-user startup tasks for the server and Windows companion. The setup dialog shows the server address and the first 10-digit pairing code.
4. In the Windows companion, open the storage page and share the folders you choose. File sharing starts with an empty list. Enable writes only on folders that need them.

For a source checkout, run `desktop/build.ps1` and `scripts/setup.ps1` in PowerShell, then run `npm start` in the repository root. For the Windows companion, build with `windows-app/build-portable.ps1` using the .NET 10 SDK and run its executable with `--project-dir` pointing to the checkout. The portable build also needs the .NET 10 Desktop Runtime. The ZIP installer includes its own .NET runtime.

## Install and pair a client

- **Android.** Verify the release APK SHA-256 and its v2/v3 signature with Android SDK `apksigner`. Install the APK, open it and add the server using the HTTPS address on the laptop. Enter the current code.
- **Windows.** Verify the published binary hashes, open the app, and use the Client tab to add the HTTPS address and enter the pairing code.
- Compare the pairing fingerprint on both screens. Open the Server tab to create another code or revoke a device. Each code expires after five minutes and works once.

## Security

Node listens on `127.0.0.1`. Use Tailscale Serve inside your tailnet and leave Funnel off. The apps validate the HTTPS certificate and hostname. Pairing pins both the HTTPS leaf certificate’s public key and the server’s application signing key. If the TLS public key changes, create a new code and pair again. Subsequent API calls use a fresh challenge signed with the paired device’s private key. Android uses Android Keystore, and the Windows app protects its device key with Windows DPAPI.

Trusted devices can start unattended sessions while the Windows user is signed in. Every control session from a paired, untrusted device needs approval on the host. The host displays a session indicator with a Stop control, enforces view-only mode, and ends live sessions when you revoke the device. Shared files are limited to explicitly configured folders by default. The bundled helper pauses screen capture and input when the Windows desktop is locked or protected. This release supports the signed-in desktop. Windows secure-desktop controls and the optional native Android RDP component are outside the release.

## Build

- Run `node --test` in the repository root.
- For Android, use JDK 17 or later, Android SDK Platform 36 and Build Tools 35.0.0. Run `android/build.ps1` to assemble and sign the APK with a new key for your checkout. Keep the ignored `signing/` folder private and backed up if you plan to update APKs signed with that key.
- Windows builds use .NET 10 SDK and the Windows .NET Framework compiler. Run `dotnet publish windows-app/PrivateServer.App/PrivateServer.App.csproj -c Release -r win-x64 --self-contained true -o release-out/Windows`, then run `installer/build-installer.ps1`.

## Uninstall

Close the Android app and uninstall it in Android Settings. On the host, run `Uninstall.cmd` from the extracted installer. It stops and removes the startup tasks and moves the installation directory to the Windows Recycle Bin. Keep a backup of its config and runtime directory first if you want to retain pairing. Disable the exact Serve HTTPS port you set up from an Administrator terminal.

```powershell
tailscale serve --https=10000 off
```

See [third-party notices](THIRD-PARTY-NOTICES.md) for dependencies and [Tailscale Serve documentation](https://tailscale.com/docs/reference/tailscale-cli/serve) for route management.
