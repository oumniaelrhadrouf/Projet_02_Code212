param(
    [Parameter(Mandatory=$true)]
    [string]$CsvPath,

    [Parameter(Mandatory=$true)]
    [string]$From,

    [Parameter(Mandatory=$true)]
    [string]$To
)

$events = Import-Csv $CsvPath

$periodStart = [DateTimeOffset]::Parse($From)
$periodEnd = [DateTimeOffset]::Parse($To)

if ($periodEnd -le $periodStart) {
    throw "Periode invalide"
}

$deliveries = @(
    foreach ($revision in ($events | Group-Object project, revision_id)) {

        $rows = $revision.Group

        $commits = @($rows.commit | Sort-Object -Unique)
        $builds = @($rows.build_number | Sort-Object -Unique)

        if ($commits.Count -ne 1 -or $builds.Count -ne 1) {
            throw "Revision incoherente : $($revision.Name)"
        }

        $accepted = @(
            $rows | Where-Object {
                $_.event -eq "RECIPE_ACCEPTED_SYNC"
            }
        )

        if ($accepted.Count -eq 0) {
            continue
        }

        if ($accepted.Count -ne 1) {
            throw "Livraison dupliquee : $($revision.Name)"
        }

        $commit = @(
            $rows | Where-Object { $_.event -eq "COMMIT" }
        )

        $successfulBuild = @(
            $rows | Where-Object { $_.event -eq "CI_SUCCESS" }
        )

        if ($commit.Count -ne 1 -or $successfulBuild.Count -ne 1) {
            throw "Evenements manquants : $($revision.Name)"
        }

        $commitTime = [DateTimeOffset]::Parse(
            $commit[0].timestamp_utc
        )

        $deliveryTime = [DateTimeOffset]::Parse(
            $accepted[0].timestamp_utc
        )

        if ($deliveryTime -lt $commitTime) {
            throw "Horodatage incoherent"
        }

        if ($deliveryTime -lt $periodStart -or
            $deliveryTime -ge $periodEnd) {
            continue
        }

        $leadTime = ($deliveryTime - $commitTime).TotalMinutes

        [PSCustomObject]@{
            Revision = $accepted[0].revision_id
            Commit = $accepted[0].commit.Substring(0, 7)
            Build = $accepted[0].build_number
            LeadTimeMinutes = [Math]::Round($leadTime, 2)
        }
    }
)

$days = ($periodEnd - $periodStart).TotalDays
$frequency = $deliveries.Count / $days

Write-Host "`n=== RESULTATS DES LIVRAISONS ==="

$deliveries | Format-Table -AutoSize

Write-Host "Versions livrees : $($deliveries.Count)"
Write-Host "Periode en jours : $days"

if ($deliveries.Count -gt 0) {
    $average = ($deliveries |
        Measure-Object LeadTimeMinutes -Average).Average

    Write-Host "Lead Time moyen (min) : $([Math]::Round($average, 2))"
}
else {
    Write-Host "Lead Time moyen : non applicable"
}

Write-Host "Frequence (livraisons/jour) : $([Math]::Round($frequency, 2))"