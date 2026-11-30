Option Explicit
Dim shell, files, project, quote, node, command, result
Set shell = CreateObject("WScript.Shell")
Set files = CreateObject("Scripting.FileSystemObject")
project = files.GetParentFolderName(WScript.ScriptFullName)
shell.CurrentDirectory = project
If Not files.FolderExists(project & "\runtime") Then files.CreateFolder(project & "\runtime")
quote = Chr(34)
node = WScript.Arguments(0)
command = quote & node & quote & " " & quote & project & "\server.mjs" & quote & " >> " & quote & project & "\runtime\server.log" & quote & " 2>&1"
result = shell.Run("cmd.exe /d /s /c " & quote & command & quote, 0, True)
WScript.Quit result
