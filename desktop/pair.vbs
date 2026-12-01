Option Explicit

Dim paths, shell, directory, node, output, code, digits, copy, lines
Set paths = CreateObject("Scripting.FileSystemObject")
Set shell = CreateObject("WScript.Shell")
directory = paths.GetParentFolderName(WScript.ScriptFullName)
node = shell.ExpandEnvironmentStrings("%ProgramFiles%\nodejs\node.exe")
If Not paths.FileExists(node) Then node = "node.exe"

Set copy = CreateObject("ADODB.Stream")
copy.Type = 2
copy.Charset = "utf-8"
copy.Open
copy.LoadFromFile directory & "\pair-message.txt"
lines = Split(Replace(copy.ReadText, vbCr, ""), vbLf)
copy.Close

On Error Resume Next
Set output = shell.Exec(Chr(34) & node & Chr(34) & " " & Chr(34) & directory & "\pair.mjs" & Chr(34))
If Err.Number <> 0 Then
    MsgBox lines(1), vbExclamation, "Private Remote Control"
    WScript.Quit 1
End If
On Error GoTo 0

code = Trim(output.StdOut.ReadAll())
Set digits = New RegExp
digits.Pattern = "^[0-9]{10}$"
If output.ExitCode <> 0 Or Not digits.Test(code) Then
    MsgBox lines(1), vbExclamation, "Private Remote Control"
    WScript.Quit 1
End If

MsgBox lines(0) & vbCrLf & vbCrLf & Left(code, 5) & "  " & Right(code, 5), vbInformation, "Private Remote Control"
