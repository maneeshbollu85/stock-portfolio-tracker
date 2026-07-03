$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$ts = [int][double]::Parse((Get-Date -UFormat %s))
$email = "copilot-test+$ts@example.com"
$pw = "TestPass123!"
$regBody = @{ fullName='Copilot Test'; email=$email; password=$pw; confirmPassword=$pw }
try {
    Invoke-WebRequest -Uri 'http://localhost:8082/register' -Method Post -Body $regBody -WebSession $session -UseBasicParsing -ErrorAction SilentlyContinue
} catch {}
$loginBody = @{ email=$email; password=$pw; rememberMe='false' }
Invoke-WebRequest -Uri 'http://localhost:8082/login' -Method Post -Body $loginBody -WebSession $session -UseBasicParsing -ErrorAction Stop
$dash = Invoke-WebRequest -Uri 'http://localhost:8082/dashboard' -WebSession $session -UseBasicParsing
if ($dash.StatusCode -ne 200) { Write-Output "DASH_STATUS:$($dash.StatusCode)"; exit 1 }
$m = [regex]::Match($dash.Content, '/report/pdf\?userId=(\d+)')
if (-not $m.Success) { Write-Output 'USERID_NOT_FOUND'; exit 2 }
$id = $m.Groups[1].Value
Write-Output "FOUND_USERID:$id"
Invoke-WebRequest -Uri "http://localhost:8082/report/pdf?userId=$id" -WebSession $session -OutFile "report_user_${id}.pdf" -UseBasicParsing
Invoke-WebRequest -Uri "http://localhost:8082/report/excel?userId=$id" -WebSession $session -OutFile "report_user_${id}.xlsx" -UseBasicParsing
Write-Output "DOWNLOADS_COMPLETE"
