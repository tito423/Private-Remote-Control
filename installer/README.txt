Private Remote Control for Windows 10 22H2 / Windows 11 x64

Verify the ZIP SHA-256, then extract all the files.
Setup needs Tailscale. If it is missing, Setup opens its download page and continues after you install it and sign in.
Setup also opens the page for MagicDNS and HTTPS certificates if they are off, and prepares the private route.
In Tailscale, turn on Run Unattended to connect before Windows sign-in. Allow only your devices. Keep Funnel off.

Run "Private Remote Control Setup.exe" (or Setup.cmd) from the signed-in owner's desktop and approve elevation with that
same account. Setup verifies the bundled Node.js and installs the server and lock-screen host as LocalSystem services.
Run Setup again to update both services and keep pairing. Open the Windows app's Server tab for a pairing code.
After installation, LocalSystem can run Setup.cmd unattended to update both services using the registered owner SID.
To use the scheduled-task setup, run Setup.cmd -Legacy after rolling back any installed server service.
For removal, follow the server-service rollback and uninstall instructions in app/README.md.

See app/README.md for the full instructions.
الدليل العربي موجود في app/README.ar.md.
بعد التثبيت، يمكن لحساب النظام المحلي تشغيل Setup.cmd دون تدخل لتحديث الخدمتين باستخدام معرّف المالك المسجّل.
