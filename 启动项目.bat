@echo off
chcp 65001 >nul
setlocal EnableExtensions

title AIQGen 一键启动

rem ============================================================
rem  AIQGen 本地开发一键启动：MySQL + 后端（Spring Boot 8080）+ 前端（Vite 5173）
rem  用法：双击运行；可选参数 nobrowser（不打开浏览器）、nopause（结束不暂停）
rem  停止：关闭「AIQGen 后端」「AIQGen 前端」两个窗口
rem ============================================================

cd /d "%~dp0"
set "ROOT=%~dp0"
if "%ROOT:~-1%"=="\" set "ROOT=%ROOT:~0,-1%"
set "MYSQL_SERVICE=MySQL80"
set "NOBROWSER="
set "NOPAUSE="
for %%A in (%*) do (
  if /I "%%~A"=="nobrowser" set "NOBROWSER=1"
  if /I "%%~A"=="nopause" set "NOPAUSE=1"
)

echo ============================================================
echo   AIQGen 一键启动（本地开发环境）
echo ============================================================
echo.

echo [1/4] 检查运行环境...
where java >nul 2>nul
if errorlevel 1 (echo [错误] 未找到 java，请安装 JDK 17 并加入 PATH & goto :fail)
where mvn >nul 2>nul
if errorlevel 1 (echo [错误] 未找到 mvn，请安装 Maven 3.9+ 并加入 PATH & goto :fail)
where node >nul 2>nul
if errorlevel 1 (echo [错误] 未找到 node，请安装 Node.js 18+ 并加入 PATH & goto :fail)
where npm >nul 2>nul
if errorlevel 1 (echo [错误] 未找到 npm，请安装 Node.js 18+ 并加入 PATH & goto :fail)
where curl >nul 2>nul
if errorlevel 1 (echo [错误] 未找到 curl，请使用 Windows 10 1803 及以上版本 & goto :fail)
echo   java / mvn / node / npm / curl 检查通过

echo [2/4] 检查 MySQL（端口 3306）...
netstat -ano | findstr /R /C:":3306 .*LISTENING" >nul 2>nul
if not errorlevel 1 (
  echo   MySQL 已在运行
) else (
  echo   MySQL 未运行，尝试启动服务 %MYSQL_SERVICE% ...
  net start %MYSQL_SERVICE% >nul 2>nul
  if errorlevel 1 (
    echo   普通权限启动失败，正在请求管理员授权（请在弹窗中点“是”）...
    powershell -NoProfile -Command "Start-Process -Verb RunAs -Wait -FilePath 'net' -ArgumentList 'start','%MYSQL_SERVICE%'" >nul 2>nul
  )
  ping -n 3 127.0.0.1 >nul
  netstat -ano | findstr /R /C:":3306 .*LISTENING" >nul 2>nul
  if errorlevel 1 (
    echo [错误] MySQL 启动失败，请以管理员身份运行本脚本，或先手动执行：net start %MYSQL_SERVICE%
    goto :fail
  )
  echo   MySQL 已启动
)

echo [3/4] 启动后端（Spring Boot，端口 8080）...
netstat -ano | findstr /R /C:":8080 .*LISTENING" >nul 2>nul
if not errorlevel 1 (
  echo   8080 已被占用，跳过后端启动（若后端已在运行可直接使用）
) else (
  if not exist "%ROOT%\aiqgen-backend\secrets-local.yml" (
    echo   [警告] 未找到 aiqgen-backend\secrets-local.yml，数据库密码可能为空；也可用环境变量 DB_PASSWORD 提供
  )
  start "AIQGen 后端" /D "%ROOT%\aiqgen-backend" cmd /k "mvn spring-boot:run"
  echo   已在新窗口启动后端，等待就绪（首次启动可能需 1~2 分钟）...
  call :wait_backend
  if errorlevel 1 (
    echo [错误] 后端 120 秒内未就绪，请查看「AIQGen 后端」窗口中的日志
    goto :fail
  )
  echo   后端已就绪：http://127.0.0.1:8080/api/health
)

echo [4/4] 启动前端（Vite，端口 5173）...
if not exist "%ROOT%\aiqgen-frontend\node_modules" (
  echo   未检测到 node_modules，先执行 npm install（首次需要几分钟）...
  pushd "%ROOT%\aiqgen-frontend"
  call npm install --no-audit --no-fund
  if errorlevel 1 (
    popd
    echo [错误] npm install 失败，请检查网络后重试
    goto :fail
  )
  popd
)
netstat -ano | findstr /R /C:":5173 .*LISTENING" >nul 2>nul
if not errorlevel 1 (
  echo   5173 已被占用，跳过前端启动
) else (
  start "AIQGen 前端" /D "%ROOT%\aiqgen-frontend" cmd /k "npm run dev"
  echo   已在新窗口启动前端，等待就绪...
  call :wait_frontend
  if errorlevel 1 (
    echo [错误] 前端 60 秒内未就绪，请查看「AIQGen 前端」窗口中的日志
    goto :fail
  )
  echo   前端已就绪：http://127.0.0.1:5173/
)

echo.
echo ============================================================
echo   启动完成！
echo     前端地址：http://127.0.0.1:5173/
echo     后端健康检查：http://127.0.0.1:8080/api/health
echo     接口文档：http://127.0.0.1:8080/swagger-ui.html
echo   停止服务：关闭「AIQGen 后端」与「AIQGen 前端」两个窗口即可
echo ============================================================
if not defined NOBROWSER start "" "http://127.0.0.1:5173/"
if not defined NOPAUSE (
  echo.
  pause
)
exit /b 0

:wait_backend
set /a __n=0
:wait_backend_loop
set /a __n+=1
curl -s -f -o NUL --max-time 2 http://127.0.0.1:8080/api/health >nul 2>nul
if not errorlevel 1 exit /b 0
if %__n% GEQ 120 exit /b 1
ping -n 2 127.0.0.1 >nul
goto :wait_backend_loop

:wait_frontend
set /a __m=0
:wait_frontend_loop
set /a __m+=1
curl -s -f -o NUL --max-time 2 http://127.0.0.1:5173/ >nul 2>nul
if not errorlevel 1 exit /b 0
if %__m% GEQ 60 exit /b 1
ping -n 2 127.0.0.1 >nul
goto :wait_frontend_loop

:fail
echo.
echo 启动失败，请根据上面的提示处理后重试。
if not defined NOPAUSE pause
exit /b 1