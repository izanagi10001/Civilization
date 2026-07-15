@echo off
chcp 65001 > nul
set OUTPUT=All_Java_Codes.txt
if exist "%OUTPUT%" del "%OUTPUT%"

echo در حال ترکیب فایل‌های جاوا...

for /R %%i in (*.java) do (
    echo. >> "%OUTPUT%"
    echo // ========================================== >> "%OUTPUT%"
    echo // File: %%~nxi >> "%OUTPUT%"
    echo // ========================================== >> "%OUTPUT%"
    echo. >> "%OUTPUT%"
    type "%%i" >> "%OUTPUT%"
)

echo.
echo عملیات تمام شد! فایل All_Java_Codes.txt ساخته شد.
pause