$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$ts = [int][double]::Parse((Get-Date -UFormat %s))
$email = "copilot-test+$ts@example.com"
$pw = "TestPass123!"
$regBody = @{ fullName='Copilot Debug'; email=$email; password=$pw; confirmPassword=$pw }
Write-Output "Registering: $email"
$reg = Invoke-WebRequest -Uri 'http://localhost:8082/register' -Method Post -Body $regBody -WebSession $session -UseBasicParsing -ErrorAction SilentlyContinue
Write-Output "REG STATUS: $($reg.StatusCode)"
if ($reg.Content -match 'alert alert-danger') { Write-Output "REG ERROR: Found alert in response" }

$loginBody = @{ email=$email; password=$pw; rememberMe='false' }
$login = Invoke-WebRequest -Uri 'http://localhost:8082/login' -Method Post -Body $loginBody -WebSession $session -UseBasicParsing -ErrorAction SilentlyContinue
Write-Output "LOGIN STATUS: $($login.StatusCode)"
if ($login.Content -match 'loginError') { Write-Output "LOGIN ERROR: loginError present" }

$dash = Invoke-WebRequest -Uri 'http://localhost:8082/dashboard' -WebSession $session -UseBasicParsing -ErrorAction SilentlyContinue
Write-Output "DASH STATUS: $($dash.StatusCode)"
if ($dash.Content -match '/report/pdf') { Write-Output 'DASH contains report link' } else { Write-Output 'DASH no report link' }

# Dump first 400 chars of dashboard
Write-Output "DASH CONTENT PREVIEW:"; $dash.Content.Substring(0,[math]::Min(400,$dash.Content.Length))
