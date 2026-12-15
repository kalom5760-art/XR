@rem
@rem XR Android wrapper — 优先使用项目自带的本地 Gradle（tools/gradle-8.9）
@rem
@echo off
setlocal
set DIRNAME=%~dp0
set APP_HOME=%DIRNAME%
for %%i in ("%APP_HOME%") do set APP_HOME=%%~fi

set LOCAL_GRADLE=%APP_HOME%..\..\tools\gradle-8.9\bin\gradle.bat
if exist "%LOCAL_GRADLE%" (
    call "%LOCAL_GRADLE%" %*
    exit /b %ERRORLEVEL%
)

@rem 兜底：使用标准 Gradle wrapper（需要 gradle-wrapper.jar + 联网）
set CLASSPATH=%APP_HOME%\gradle\wrapper\gradle-wrapper.jar
set JAVA_EXE=%JAVA_HOME%\bin\java.exe
if not exist "%JAVA_EXE%" set JAVA_EXE=java.exe
"%JAVA_EXE%" -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %*
exit /b %ERRORLEVEL%
