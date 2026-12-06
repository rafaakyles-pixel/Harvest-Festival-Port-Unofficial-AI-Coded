# Fixture exclusiva do mundo de teste: preserva os bytes de todas as demais tags.
param([Parameter(Mandatory)][string]$Path, [Parameter(Mandatory)][string]$Backup)
$ErrorActionPreference='Stop'
if (Test-Path -LiteralPath $Backup) { throw 'Backup já existe; não sobrescrever.' }
$inputStream=[IO.File]::OpenRead((Resolve-Path -LiteralPath $Path))
$gzip=[IO.Compression.GZipStream]::new($inputStream,[IO.Compression.CompressionMode]::Decompress)
$memory=[IO.MemoryStream]::new()
try { $gzip.CopyTo($memory) } finally { $gzip.Dispose(); $inputStream.Dispose() }
$bytes=$memory.ToArray(); $memory.Position=0
$reader=[IO.BinaryReader]::new($memory)
$script:cutStart=-1; $script:cutEnd=-1
function Read-Big([int]$Size) {
    $b=$reader.ReadBytes($Size)
    if ($b.Length -ne $Size) { throw 'NBT truncado' }
    [Array]::Reverse($b)
    if ($Size -eq 2) { [BitConverter]::ToUInt16($b,0) } else { [BitConverter]::ToInt32($b,0) }
}
function Read-Name { [Text.Encoding]::UTF8.GetString($reader.ReadBytes((Read-Big 2))) }
function Skip-Bytes([long]$Count) {
    if ($Count -lt 0 -or $memory.Position+$Count -gt $memory.Length) { throw 'Comprimento NBT inválido' }
    $memory.Position += $Count
}
function Skip-Tag([int]$Type,[string]$Parent) {
    switch ($Type) {
        1 { Skip-Bytes 1 }
        2 { Skip-Bytes 2 }
        3 { Skip-Bytes 4 }
        4 { Skip-Bytes 8 }
        5 { Skip-Bytes 4 }
        6 { Skip-Bytes 8 }
        7 { Skip-Bytes (Read-Big 4) }
        8 { Skip-Bytes (Read-Big 2) }
        9 {
            $element=$reader.ReadByte(); $count=Read-Big 4
            if ($count -lt 0) { throw 'Lista NBT inválida' }
            for($i=0;$i -lt $count;$i++) { Skip-Tag $element "$Parent/[]" }
        }
        10 {
            while ($true) {
                $start=$memory.Position; $next=$reader.ReadByte()
                if ($next -eq 0) { break }
                $name=Read-Name
                Skip-Tag $next "$Parent/$name"
                if ($Parent -eq '/neoforge:attachments' -and $name -eq 'harvestfestival:bed_memory') {
                    if ($script:cutStart -ge 0) { throw 'Entrada duplicada' }
                    $script:cutStart=$start; $script:cutEnd=$memory.Position
                }
            }
        }
        11 { Skip-Bytes ((Read-Big 4)*4L) }
        12 { Skip-Bytes ((Read-Big 4)*8L) }
        default { throw "Tipo NBT desconhecido: $Type" }
    }
}
try {
    if ($reader.ReadByte() -ne 10) { throw 'Raiz não composta' }
    $null=Read-Name; Skip-Tag 10 ''
    if ($memory.Position -ne $memory.Length -or $script:cutStart -lt 0) { throw 'Fixture não encontrada ou NBT incompleto' }
    Copy-Item -LiteralPath $Path -Destination $Backup
    $output=[IO.MemoryStream]::new()
    $compressed=[IO.Compression.GZipStream]::new($output,[IO.Compression.CompressionMode]::Compress,$true)
    try {
        $compressed.Write($bytes,0,[int]$script:cutStart)
        $compressed.Write($bytes,[int]$script:cutEnd,$bytes.Length-[int]$script:cutEnd)
    } finally { $compressed.Dispose() }
    [IO.File]::WriteAllBytes((Resolve-Path -LiteralPath $Path),$output.ToArray())
    $output.Dispose()
    "Removida somente bed_memory; backup: $Backup"
} finally { $reader.Dispose(); $memory.Dispose() }
