Attribute VB_Name = "Challenge"
Option Explicit

' SYSTEM COMPROMISED - CTF DIDATTICA
' Tutte le finestre sono simulate; nessun comando al sistema operativo.
' Per funzionare, questo modulo deve essere importato in un DOCM.

Public Sub AvviaSimulazione()
    On Error GoTo FineControllato

    Dim prova As Integer
    Dim risposta As String
    Dim ok As Boolean

    MsgBox "SYSTEM COMPROMISED" & vbCrLf & vbCrLf & _
           "Anomalia nel registro degli archivi." & vbCrLf & _
           "La sessione e' stata intercettata.", _
           vbCritical + vbOKOnly, "ALERT 0x041"

    MsgBox "SIMULAZIONE DIDATTICA / CTF" & vbCrLf & vbCrLf & _
           "Nessun file e' stato modificato." & vbCrLf & _
           "Per sbloccare la sessione servono DUE token." & vbCrLf & _
           "Esamina documento, testo nascosto e proprieta' del file.", _
           vbInformation + vbOKOnly, "PROTOCOLLO DI RIPRISTINO"

    ok = False
    For prova = 1 To 3
        risposta = InputBox("FASE 1 / 2" & vbCrLf & vbCrLf & _
                           "Trova il token del canale A nel testo non visibile." & vbCrLf & _
                           "Tentativo " & CStr(prova) & " di 3.", _
                           "RECOVERY - CHANNEL A")
        If StrComp(Trim$(risposta), "NEON", vbTextCompare) = 0 Then
            ok = True
            Exit For
        End If
        If Len(Trim$(risposta)) = 0 Then Exit Sub
        MsgBox "Token A non valido. Ricontrolla le opzioni di visualizzazione di Word.", _
               vbExclamation, "ACCESSO NEGATO"
    Next prova

    If Not ok Then
        MsgBox "Sessione terminata. Chiudi e riapri il file per riprovare.", _
               vbInformation, "CTF"
        Exit Sub
    End If

    ok = False
    For prova = 1 To 3
        risposta = InputBox("FASE 2 / 2" & vbCrLf & vbCrLf & _
                           "Nelle proprieta' del file, la voce ripristino e' in Base64." & vbCrLf & _
                           "Decodificala e inserisci la parola ottenuta." & vbCrLf & _
                           "Tentativo " & CStr(prova) & " di 3.", _
                           "RECOVERY - CHANNEL B")
        If StrComp(Trim$(risposta), "ORBIT", vbTextCompare) = 0 Then
            ok = True
            Exit For
        End If
        If Len(Trim$(risposta)) = 0 Then Exit Sub
        MsgBox "Token B errato. Controlla il valore della proprieta' Parole chiave.", _
               vbExclamation, "ACCESSO NEGATO"
    Next prova

    If Not ok Then
        MsgBox "Sessione terminata. Chiudi e riapri il file per riprovare.", _
               vbInformation, "CTF"
        Exit Sub
    End If

    MsgBox "ACCESSO RIPRISTINATO" & vbCrLf & vbCrLf & _
           "Complimenti, hai completato la sfida!" & vbCrLf & vbCrLf & _
           "FLAG: FLAG{SYSTEM_COMPROMISED_WORD_AUDIT}", _
           vbInformation + vbOKOnly, "MISSION COMPLETE"
    Exit Sub

FineControllato:
    MsgBox "La simulazione e' stata interrotta senza modificare il sistema.", _
           vbInformation, "CTF"
End Sub
