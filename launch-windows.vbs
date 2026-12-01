Option Explicit
Dim shell, files, project, quote, node, command, result, mode
Set shell = CreateObject("WScript.Shell")
Set files = CreateObject("Scripting.FileSystemObject")
project = files.GetParentFolderName(WScript.ScriptFullName)
shell.CurrentDirectory = project
If Not files.FolderExists(project & "\runtime") Then files.CreateFolder(project & "\runtime")
quote = Chr(34)
node = WScript.Arguments(0)
mode = ""
If WScript.Arguments.Count = 2 Then
    If WScript.Arguments(1) = "--before-logon" Then mode = " --before-logon"
End If
command = quote & node & quote & " " & quote & project & "\server.mjs" & quote & mode & " >> " & quote & project & "\runtime\server.log" & quote & " 2>&1"
result = shell.Run("cmd.exe /d /s /c " & quote & command & quote, 0, True)
WScript.Quit result
