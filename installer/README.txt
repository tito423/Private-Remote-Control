Private Server Public for Windows 10/11 x64

1. Install Node.js LTS, Tailscale, and Microsoft Edge WebView2 Runtime.
2. Enable MagicDNS and HTTPS certificates on your tailnet. Allow only your
   approved devices to reach the host's HTTPS port.
3. In an Administrator PowerShell run:
   tailscale serve --bg --https=10000 http://127.0.0.1:4872
4. Run Setup.cmd from this extracted directory in your ordinary Windows session.
5. Pair the Android or Windows client using the address and code on the host.

Use app/README.md or app/README.ar.md for more details.
Uninstall.cmd stops startup tasks and moves the installation to the Recycle Bin.
Disable the Serve route from Administrator PowerShell using:
   tailscale serve --https=10000 off
