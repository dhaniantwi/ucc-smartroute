Write-Host "Building UCC SmartRoute browser application..." -ForegroundColor Cyan
mvn clean package dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/dependency
if ($LASTEXITCODE -ne 0) {
    Write-Error "Build failed. Review the Maven output above."
    exit $LASTEXITCODE
}

Write-Host "Starting UCC SmartRoute at http://localhost:8080" -ForegroundColor Green
java --add-modules jdk.httpserver -cp "target/ucc-smartroute-1.0.0.jar;target/dependency/*" gh.ucc.smartroute.web.SmartRouteServer
