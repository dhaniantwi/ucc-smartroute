Write-Host "Building UCC SmartRoute browser application..." -ForegroundColor Cyan
mvn clean package
if ($LASTEXITCODE -ne 0) {
    Write-Error "Build failed. Review the Maven output above."
    exit $LASTEXITCODE
}

Write-Host "Starting UCC SmartRoute at http://localhost:8080" -ForegroundColor Green
java --add-modules jdk.httpserver -cp target/ucc-smartroute-1.0.0.jar gh.ucc.smartroute.web.SmartRouteServer
