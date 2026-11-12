param([int]$Puerto=2450,[string]$BaseDatos='panaderia_db')
$ErrorActionPreference='Stop'
Set-Location -LiteralPath $PSScriptRoot
if($BaseDatos -notmatch '^[a-zA-Z0-9_]+$'){throw 'Nombre de base inválido'}
if(-not $env:DB_PASSWORD){
    $secreto=Read-Host 'Contraseña MySQL del usuario root (no se guarda en archivos)' -AsSecureString
    $ptr=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($secreto)
    try{$env:DB_PASSWORD=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)}finally{[Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)}
}
$env:DB_USER='root'
$env:DB_URL="jdbc:mysql://localhost:3306/${BaseDatos}?useSSL=false&serverTimezone=America/Lima"
$env:SERVER_PORT=[string]$Puerto
try{
    if(Test-Path -LiteralPath 'target\PanaderiaPasteleria-0.0.1-SNAPSHOT.jar'){
        & java -jar 'target\PanaderiaPasteleria-0.0.1-SNAPSHOT.jar'
    }else{
        & .\mvnw.cmd spring-boot:run
    }
}finally{Remove-Item Env:\DB_PASSWORD -ErrorAction SilentlyContinue}
