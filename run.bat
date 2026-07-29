@echo off
:: 设置 JDK 21 环境变量
set JAVA_HOME=C:\Program Files\Java\jdk-21
set PATH=C:\Program Files\Java\jdk-21\bin;%PATH%

:: 显示当前 Java 版本
echo 当前 Java 版本:
java -version
echo.

:: 执行 Maven 命令
if "%1"=="" (
    echo 使用方法: run.bat [maven命令]
    echo 例如: run.bat compile, run.bat test, run.bat spring-boot:run
) else (
    echo 执行命令: mvnw.cmd %*
    echo.
    .\mvnw.cmd %*
)