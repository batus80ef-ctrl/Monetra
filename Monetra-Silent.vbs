Set fso = CreateObject("Scripting.FileSystemObject")
Set sh = CreateObject("WScript.Shell")
rootDir = fso.GetParentFolderName(WScript.ScriptFullName)
sh.CurrentDirectory = rootDir
javaw = ""
envHome = sh.ExpandEnvironmentStrings("%JAVA_HOME%")
If envHome <> "%JAVA_HOME%" And fso.FileExists(envHome & "\bin\javaw.exe") Then javaw = envHome & "\bin\javaw.exe"
If javaw = "" Then javaw = "javaw"
sh.Run """" & javaw & """ -Dfile.encoding=UTF-8 -jar """ & rootDir & "\Monetra.jar""", 0, False
