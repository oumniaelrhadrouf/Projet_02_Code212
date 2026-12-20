$rows = Import-Csv "$PSScriptRoot/benchmark-results.csv"

if (@($rows.commit | Sort-Object -Unique).Count -ne 1) {
    throw "Comparaison invalide : commits differents"
}

$cold = @($rows | Where-Object {
    $_.mode -eq "COLD" -and $_.exit_code -eq "0"
})

$warm = @($rows | Where-Object {
    $_.mode -eq "WARM" -and $_.exit_code -eq "0"
})

if ($cold.Count -ne 2 -or $warm.Count -ne 2) {
    throw "Echantillon incomplet"
}

$culture = [Globalization.CultureInfo]::InvariantCulture

$before = ($cold | ForEach-Object {
    [double]::Parse($_.seconds, $culture)
} | Measure-Object -Average).Average

$after = ($warm | ForEach-Object {
    [double]::Parse($_.seconds, $culture)
} | Measure-Object -Average).Average

$gain = (($before - $after) / $before) * 100

Write-Host "=== COMPARAISON AVANT / APRES ==="
Write-Host "Runs COLD : $($cold.Count)"
Write-Host "Runs WARM : $($warm.Count)"
Write-Host "Moyenne COLD (s) : $([Math]::Round($before, 3))"
Write-Host "Moyenne WARM (s) : $([Math]::Round($after, 3))"
Write-Host "Reduction (%) : $([Math]::Round($gain, 2))"