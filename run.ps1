# 设置 JDK 21 环境
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
$env:PATH = "C:\Program Files\Java\jdk-21\bin;$env:PATH"

# 显示当前 Java 版本
Write-Host "=== Java 版本信息 ===" -ForegroundColor Green
java -version
Write-Host ""

# 执行 Maven 命令
if ($args.Count -eq 0) {
    Write-Host "使用方法: .\run.ps1 [maven命令]" -ForegroundColor Yellow
    Write-Host "例如: .\run.ps1 compile" -ForegroundColor Yellow
    Write-Host "      .\run.ps1 clean compile" -ForegroundColor Yellow
    Write-Host "      .\run.ps1 spring-boot:run" -ForegroundColor Yellow
} else {
    Write-Host "执行命令: mvnw.cmd $args" -ForegroundColor Green
    Write-Host ""
    & .\mvnw.cmd $args
}