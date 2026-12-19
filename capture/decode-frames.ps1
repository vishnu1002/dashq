param(
    [Parameter(Mandatory = $true)]
    [string]$Path
)

if (-not (Test-Path $Path)) {
    Write-Error "File not found: $Path"
    exit 1
}

$counts = @{}

function Decode-Frame {
    param([byte[]]$b)

    $sum = 0
    for ($i = 0; $i -lt 18; $i++) { $sum += [int]$b[$i] }
    $checksumOk = (([int]$b[18] + ($sum % 256)) -eq 255)
    $id = [int]$b[1]
    $warn = if ($checksumOk) { "" } else { "  [bad checksum]" }

    switch ($id) {
        0x10 {
            $speed = [int]$b[2]
            $odo = ((([int]$b[3] -shl 16) -bor ([int]$b[4] -shl 8) -bor [int]$b[5])) / 10.0
            $modeByte = [int]$b[11]
            $mode = if ($modeByte -eq 1) { "ECO" } elseif ($modeByte -eq 2) { "POWER" } elseif ($modeByte -eq 34) { "POWER" } else { "ECO" }
            $ig = if (([int]$b[12] -band 0x80) -eq 0x80) { "OFF" } else { "ON" }
            $trip = ((([int]$b[14] -shl 16) -bor ([int]$b[15] -shl 8) -bor [int]$b[16])) / 10.0
            "0x10 speed={0,3} km/h  odo={1,9:F1} km  mode={2,-5} IG={3,-3} trip={4,7:F1} km  tripMode={5}{6}" -f $speed, $odo, $mode, $ig, $trip, [int]$b[18], $warn
        }
        0x13 {
            $bat = [int]$b[2]
            $range = ((([int]$b[3] -shl 8) -bor [int]$b[4])) / 10.0
            "0x13 battery={0,3}%  range={1,7:F1} km{2}" -f $bat, $range, $warn
        }
        0x19 {
            $a = ((([int]$b[3] -shl 8) -bor [int]$b[4])) / 10.0
            $t = ((([int]$b[9] -shl 8) -bor [int]$b[10])) / 10.0
            "0x19 tripA={0,7:F1} km  tripB={1,7:F1} km{2}" -f $a, $t, $warn
        }
        0x6D {
            $sku = [System.Text.Encoding]::UTF8.GetString($b, 2, 12).Trim()
            $rev = ([int]$b[15] -shl 8) -bor [int]$b[16]
            "0x6D sku={0}  partRev={1}{2}" -f $sku, $rev, $warn
        }
        0x9D {
            "0x9D cluster version frame  {0}{1}" -f (($b | ForEach-Object { $_.ToString("X2") }) -join ''), $warn
        }
        default {
            "0x{0:X2} unhandled frame{1}" -f $id, $warn
        }
    }
}

Get-Content $Path | ForEach-Object {
    $line = $_
    $hex = $null
    if ($line -match 'RX\s+([0-9A-Fa-f]{40,})') {
        $hex = $matches[1]
    } elseif ($line -match 'cluster\s*==\s*([0-9A-Fa-f]{40,})') {
        $hex = $matches[1]
    } elseif ($line -match '^\s*([0-9A-Fa-f]{40})\s*$') {
        $hex = $matches[1]
    }
    if (-not $hex) { return }

    $hex = $hex.Substring(0, 40)
    $bytes = New-Object byte[] 20
    for ($i = 0; $i -lt 20; $i++) {
        $bytes[$i] = [Convert]::ToByte($hex.Substring($i * 2, 2), 16)
    }

    $start = [int]$bytes[0]
    if ($start -ne 0x5A -and $start -ne 0x9B) { return }

    $id = [int]$bytes[1]
    if ($counts.ContainsKey($id)) { $counts[$id]++ } else { $counts[$id] = 1 }

    Decode-Frame -b $bytes
}

""
"Frames by data id:"
$counts.GetEnumerator() | Sort-Object Name | ForEach-Object {
    "  0x{0:X2}  {1}" -f $_.Name, $_.Value
}
