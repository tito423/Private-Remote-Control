Private Remote Control for Windows 10 22H2 / Windows 11 x64

Verify the ZIP SHA-256, then extract all the files.
Sign in to Tailscale and enable MagicDNS, HTTPS certificates and Run Unattended.
Allow only your devices to reach the private Serve route. Keep Funnel off.
From Administrator PowerShell, prepare the private route:
    tailscale serve --bg --https=10000 http://127.0.0.1:4872

Run "Private Remote Control Setup.exe" (or Setup.cmd) in your normal Windows session. Setup verifies and installs Node.js LTS
for your account and asks for one administrator approval to install the lock-screen
service and the before-sign-in task. The setup dialog shows the address and pairing code.
Run "Private Remote Control Uninstall.exe" (or Uninstall.cmd) to remove the service and tasks, then disable the matching Serve route.

See app/README.md for the full instructions.
الدليل العربي موجود في app/README.ar.md.
