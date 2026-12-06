# Leitura de evidências NBT do mundo de teste; nunca grava o arquivo consultado.
param([Parameter(Mandatory)][string]$Path)
$stream = [IO.File]::OpenRead((Resolve-Path -LiteralPath $Path))
$gzip = [IO.Compression.GZipStream]::new($stream, [IO.Compression.CompressionMode]::Decompress)
$reader = [IO.BinaryReader]::new($gzip)
function Read-Number([string]$Kind, [int]$Size) {
    $bytes = $reader.ReadBytes($Size)
    if ($bytes.Length -ne $Size) { throw 'NBT truncado' }
    [Array]::Reverse($bytes)
    switch ($Kind) {
        short { [BitConverter]::ToInt16($bytes,0) }
        int { [BitConverter]::ToInt32($bytes,0) }
        long { [BitConverter]::ToInt64($bytes,0) }
        float { [BitConverter]::ToSingle($bytes,0) }
        double { [BitConverter]::ToDouble($bytes,0) }
    }
}
function Read-Text {
    $length = Read-Number short 2
    [Text.Encoding]::UTF8.GetString($reader.ReadBytes($length))
}
function Read-Tag([int]$Type) {
    switch ($Type) {
        1 { $reader.ReadSByte() }
        2 { Read-Number short 2 }
        3 { Read-Number int 4 }
        4 { Read-Number long 8 }
        5 { Read-Number float 4 }
        6 { Read-Number double 8 }
        7 { ,$reader.ReadBytes((Read-Number int 4)) }
        8 { Read-Text }
        9 {
            $element = $reader.ReadByte(); $count = Read-Number int 4
            $values = @(); for ($i=0; $i -lt $count; $i++) { $values += ,(Read-Tag $element) }
            ,$values
        }
        10 {
            $value = [ordered]@{}
            while (($next = $reader.ReadByte()) -ne 0) { $name = Read-Text; $value[$name] = Read-Tag $next }
            $value
        }
        11 { $count = Read-Number int 4; $values=@(); for($i=0;$i -lt $count;$i++){ $values += Read-Number int 4 }; ,$values }
        12 { $count = Read-Number int 4; $values=@(); for($i=0;$i -lt $count;$i++){ $values += Read-Number long 8 }; ,$values }
        default { throw "Tipo NBT desconhecido: $Type" }
    }
}
try {
    $rootType = $reader.ReadByte(); $null = Read-Text
    Read-Tag $rootType | ConvertTo-Json -Depth 100
} finally { $reader.Dispose(); $gzip.Dispose(); $stream.Dispose() }
