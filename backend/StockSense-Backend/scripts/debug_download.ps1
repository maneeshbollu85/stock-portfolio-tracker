$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$ts = [int][double]::Parse((Get-Date -UFormat %s))
$email = "copilot-dl+$ts@example.com"
$pw = "TestPass123!"
$regBody = @{ fullName='Copilot DL'; email=$email; password=$pw; confirmPassword=$pw }
Write-Output "Registering: $email"
$reg = Invoke-WebRequest -Uri 'http://localhost:8082/register' -Method Post -Body $regBody -WebSession $session -UseBasicParsing -ErrorAction SilentlyContinue
Write-Output "REG STATUS: $($reg.StatusCode)"

$loginBody = @{ email=$email; password=$pw; rememberMe='false' }
$login = Invoke-WebRequest -Uri 'http://localhost:8082/login' -Method Post -Body $loginBody -WebSession $session -UseBasicParsing -ErrorAction SilentlyContinue
Write-Output "LOGIN STATUS: $($login.StatusCode)"

$dash = Invoke-WebRequest -Uri 'http://localhost:8082/dashboard' -WebSession $session -UseBasicParsing -ErrorAction SilentlyContinue
Write-Output "DASH STATUS: $($dash.StatusCode)"
$m = [regex]::Match($dash.Content, '/report/pdf\?userId=(\d+)')
if (-not $m.Success) { Write-Output 'USERID_NOT_FOUND'; exit 2 }
$id = $m.Groups[1].Value
Write-Output "FOUND_USERID:$id"
Invoke-WebRequest -Uri "http://localhost:8082/report/pdf?userId=$id" -WebSession $session -OutFile "report_user_${id}.pdf" -UseBasicParsing -ErrorAction SilentlyContinue
Invoke-WebRequest -Uri "http://localhost:8082/report/excel?userId=$id" -WebSession $session -OutFile "report_user_${id}.xlsx" -UseBasicParsing -ErrorAction SilentlyContinue
Write-Output "DOWNLOADS_COMPLETE"
