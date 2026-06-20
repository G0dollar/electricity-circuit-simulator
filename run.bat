@echo off
echo =========================================
echo Compiling Electricity Circuit Simulator...
echo =========================================
javac *.java
if %errorlevel% neq 0 (
    echo [ERROR] Compilation failed!
    pause
    exit /b %errorlevel%
)
echo =========================================
echo Launching Simulator...
echo =========================================
java CircuitSim
