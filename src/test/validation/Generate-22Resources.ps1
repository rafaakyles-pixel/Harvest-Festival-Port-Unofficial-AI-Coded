# Reproduz os recursos visuais/dados da 22-B a partir da referência somente leitura.
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path "$PSScriptRoot/../../..").Path
$original = Join-Path $root 'reference/original-1.12.2/src/main/resources/assets/harvestfestival'
$resources = Join-Path $root 'src/main/resources'
function Write-Json($path, $value) {
    $target = Join-Path $resources $path
    New-Item -ItemType Directory -Path (Split-Path $target) -Force | Out-Null
    $value | ConvertTo-Json -Depth 100 | Set-Content -LiteralPath $target -Encoding utf8
}
function Modern-Texture([string]$value) {
    $value = $value.Replace('harvestfestival:blocks/', 'harvestfestival:block/')
    $value = $value.Replace('blocks/log_big_oak_top', 'minecraft:block/dark_oak_log_top').Replace('blocks/log_big_oak', 'minecraft:block/dark_oak_log')
    foreach ($wood in @('oak','spruce')) {
        $value = $value.Replace("blocks/log_${wood}_top", "minecraft:block/${wood}_log_top").Replace("blocks/log_${wood}", "minecraft:block/${wood}_log")
    }
    return $value
}
$names = @('branch_small','branch_medium','branch_large','stump_small','stump_medium','stump_large','stone_small','stone_medium','stone_large','boulder_small','boulder_medium','boulder_large','weed')
$portuguese = @('Galho pequeno','Galho médio','Galho grande','Toco pequeno','Toco médio','Toco grande','Pedra pequena','Pedra média','Pedra grande','Rochedo pequeno','Rochedo médio','Rochedo grande','Erva daninha')
$prices = @(1,2,4,3,5,10,1,2,4,3,5,10,1)
$parent = Get-Content "$original/models/block/gathering/gather_all.json" -Raw | ConvertFrom-Json -AsHashtable
$parent.parent = 'minecraft:block/cube_all'
Write-Json 'assets/harvestfestival/models/block/gathering/gather_all.json' $parent
foreach ($family in @('wood','rock')) {
    $source = Get-Content "$original/blockstates/$family.json" -Raw | ConvertFrom-Json -AsHashtable
    foreach ($pair in $source.variants.GetEnumerator()) {
        $name = $pair.Key.Split('=')[1]
        $variants = @()
        $modelIndices = @{}
        foreach ($variant in $pair.Value) {
            $key = $variant.textures | ConvertTo-Json -Compress
            if (-not $modelIndices.ContainsKey($key)) { $modelIndices[$key] = $modelIndices.Count }
            $index = $modelIndices[$key]
            $modelName = "gathering/${name}_$index"
            $model = Get-Content "$original/models/block/gathering/$name.json" -Raw | ConvertFrom-Json -AsHashtable
            foreach ($texture in $variant.textures.GetEnumerator()) { $model.textures[$texture.Key] = $texture.Value }
            foreach ($key in @($model.textures.Keys)) { $model.textures[$key] = Modern-Texture $model.textures[$key] }
            Write-Json "assets/harvestfestival/models/block/$modelName.json" $model
            $entry = [ordered]@{model="harvestfestival:block/$modelName"}
            if ($variant.Contains('y')) { $entry.y = $variant.y }
            $variants += $entry
        }
        Write-Json "assets/harvestfestival/blockstates/$name.json" @{variants=@{''=$variants}}
        Write-Json "assets/harvestfestival/models/item/$name.json" @{parent="harvestfestival:block/gathering/${name}_0"}
    }
}
$weedVariants = @()
foreach ($suffix in @('','1','2','3')) {
    $model = Get-Content "$original/models/block/flowers/weed$suffix.json" -Raw | ConvertFrom-Json -AsHashtable
    $model.parent = 'minecraft:block/tinted_cross'
    $model.textures.cross = Modern-Texture $model.textures.cross
    $model.render_type = 'minecraft:cutout'
    Write-Json "assets/harvestfestival/models/block/gathering/weed$suffix.json" $model
    $weedVariants += @{model="harvestfestival:block/gathering/weed$suffix"}
}
Write-Json 'assets/harvestfestival/blockstates/weed.json' @{variants=@{''=$weedVariants}}
Write-Json 'assets/harvestfestival/models/item/weed.json' @{parent='minecraft:item/generated';textures=@{layer0='harvestfestival:block/weed'}}
New-Item -ItemType Directory -Path "$resources/assets/harvestfestival/textures/block" -Force | Out-Null
foreach ($texture in @('stone0','stone1','stone2','weed','weed1','weed2','weed3')) {
    Copy-Item -LiteralPath "$original/textures/blocks/$texture.png" -Destination "$resources/assets/harvestfestival/textures/block/$texture.png"
}
for ($i=0; $i -lt $names.Count; $i++) {
    $name=$names[$i]
    $itemModel = @{type='minecraft:model';model="harvestfestival:item/$name"}
    if ($name -eq 'weed') { $itemModel.tints = @(@{type='minecraft:constant';value=4764952}) }
    Write-Json "assets/harvestfestival/items/$name.json" @{model=$itemModel}
    Write-Json "data/harvestfestival/loot_table/blocks/$name.json" @{type='minecraft:block';pools=@(@{rolls=1;entries=@(@{type='minecraft:item';name="harvestfestival:$name"});conditions=@(@{condition='minecraft:survives_explosion'})})}
    Write-Json "data/harvestfestival/tags/item/field_resources/$name.json" @{values=@("harvestfestival:$name")}
    Write-Json "data/harvestfestival/shipping_prices/tags/harvestfestival/field_resources/$name.json" @{price=$prices[$i];priority=0}
}
foreach ($lang in @('en_us','pt_br')) {
    $file = "$resources/assets/harvestfestival/lang/$lang.json"
    $values = Get-Content $file -Raw | ConvertFrom-Json -AsHashtable
    for ($i=0; $i -lt $names.Count; $i++) {
        $label = if ($lang -eq 'pt_br') { $portuguese[$i] } else { (Get-Culture).TextInfo.ToTitleCase($names[$i].Replace('_',' ')) }
        $values["block.harvestfestival.$($names[$i])"]=$label
    }
    Write-Json "assets/harvestfestival/lang/$lang.json" $values
}
Write-Json 'data/harvestfestival/tags/block/dead_crop_wood.json' @{values=@($names[0..5] | ForEach-Object {"harvestfestival:$_"})}
Write-Json 'data/harvestfestival/tags/block/dead_crop_rock.json' @{values=@($names[6..11] | ForEach-Object {"harvestfestival:$_"})}
Write-Json 'data/harvestfestival/tags/block/dead_crop_weeds.json' @{values=@('harvestfestival:weed')}
Write-Json 'data/harvestfestival/tags/block/weed_soils.json' @{values=@('minecraft:grass_block','minecraft:dirt','minecraft:coarse_dirt','minecraft:podzol','minecraft:farmland')}
Write-Json 'data/harvestfestival/tags/item/field_resources.json' @{values=@($names | ForEach-Object {"harvestfestival:$_"})}
foreach ($family in @('axe','pickaxe')) {
    $path="data/minecraft/tags/block/mineable/$family.json"
    $tag= if (Test-Path "$resources/$path") {Get-Content "$resources/$path" -Raw | ConvertFrom-Json -AsHashtable} else {@{values=@()}}
    $tag.values=@($tag.values | Where-Object {$_ -notin @('#harvestfestival:dead_crop_wood','#harvestfestival:dead_crop_rock')})
    $tag.values+= if ($family -eq 'axe') {'#harvestfestival:dead_crop_wood'} else {'#harvestfestival:dead_crop_rock'}
    Write-Json $path $tag
}
foreach ($entry in @(@('stone','stone_small','stone_medium','stone_large'),@('iron','boulder_small','boulder_medium'),@('diamond','boulder_large'))) {
    Write-Json "data/minecraft/tags/block/needs_$($entry[0])_tool.json" @{values=@($entry[1..($entry.Count-1)] | ForEach-Object {"harvestfestival:$_"})}
}
$path='data/minecraft/tags/block/maintains_farmland.json'
$tag=Get-Content "$resources/$path" -Raw | ConvertFrom-Json -AsHashtable
$tag.values=@($tag.values | Where-Object {$_ -ne 'harvestfestival:weed'}) + 'harvestfestival:weed'
Write-Json $path $tag
