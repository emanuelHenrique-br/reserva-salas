Option Explicit
Dim shell, fs, pasta, java, candidato, env
Set shell = CreateObject("WScript.Shell")
Set fs = CreateObject("Scripting.FileSystemObject")
Set env = shell.Environment("PROCESS")
pasta = fs.GetParentFolderName(WScript.ScriptFullName)
shell.CurrentDirectory = pasta
java = ""
If env("JAVA_HOME") <> "" Then
    candidato = fs.BuildPath(env("JAVA_HOME"), "bin\javaw.exe")
    If fs.FileExists(candidato) Then java = candidato
End If
If java = "" Then
    Dim item
    For Each item In Split(env("PATH"), ";")
        If item <> "" Then
            candidato = fs.BuildPath(Replace(item, """", ""), "javaw.exe")
            If fs.FileExists(candidato) Then
                java = candidato
                Exit For
            End If
        End If
    Next
End If
If java = "" Then
    MsgBox "Instale o JDK 17 ou superior e configure o Java no PATH.", vbExclamation, "Java nao encontrado"
    WScript.Quit 1
End If
shell.Run """" & java & """ -Dfile.encoding=UTF-8 --source 17 """ & fs.BuildPath(pasta, "Iniciar.java") & """ Servidor", 0, False
