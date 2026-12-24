Private Remote Control for Windows 10 22H2 / Windows 11 x64

Verify the ZIP SHA-256, then extract all the files.
Setup needs Tailscale. If it is missing, Setup opens its download page and continues after you install it and sign in.
Setup also opens the page for MagicDNS and HTTPS certificates if they are off, and prepares the private route.
In Tailscale, turn on Run Unattended to connect before Windows sign-in. Allow only your devices. Keep Funnel off.

Run "Private Remote Control Setup.exe" (or Setup.cmd) in your normal Windows session. Setup verifies and installs Node.js LTS
for your account and asks for one administrator approval to install the lock-screen
service and the before-sign-in task. The setup dialog shows the address and pairing code.
Run "Private Remote Control Uninstall.exe" (or Uninstall.cmd) to remove the service and tasks, then disable the matching Serve route.

See app/README.md for the full instructions.
الدليل العربي موجود في app/README.ar.md.
