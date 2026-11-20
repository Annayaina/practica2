$ErrorActionPreference = 'Stop'

function New-FixturePackages($feed) {
    Add-Type -AssemblyName System.IO.Compression
    foreach ($manifest in (Get-ChildItem tests/nuget -Filter '*.nuspec')) {
        $file = Join-Path $feed ($manifest.BaseName + '.1.0.0.nupkg')
        $stream = [IO.File]::Open($file, [IO.FileMode]::Create)
        $archive = [IO.Compression.ZipArchive]::new($stream, [IO.Compression.ZipArchiveMode]::Create)
        try {
            $output = $archive.CreateEntry($manifest.Name).Open()
            try {
                $bytes = [IO.File]::ReadAllBytes($manifest.FullName)
                $output.Write($bytes, 0, $bytes.Length)
            } finally {
                $output.Dispose()
            }
            $null = $archive.CreateEntry('lib/netstandard2.0/_._')
        } finally {
            $archive.Dispose()
            $stream.Dispose()
        }
    }
}

function Read-PlantUml($path) {
    $nodes = @{}
    $edges = foreach ($line in Get-Content -LiteralPath $path) {
        if ($line -match '^rectangle "(.+)" as (p\d+)$') {
            $nodes[$Matches[2]] = $Matches[1].ToLowerInvariant()
        } elseif ($line -match '^(p\d+) --> (p\d+)$') {
            $nodes[$Matches[1]] + ' -> ' + $nodes[$Matches[2]]
        }
    }
    @{ Nodes = @($nodes.Values); Edges = @($edges) }
}

function Read-NugetGraph($path) {
    $assets = Get-Content -LiteralPath $path -Raw | ConvertFrom-Json
    $target = ($assets.targets.PSObject.Properties | Select-Object -First 1).Value
    $nodes = @{}
    foreach ($entry in $target.PSObject.Properties) {
        $key = $entry.Name.Split('/')[0]
        $nodes[$key] = $entry.Name.Replace('/', ' ').ToLowerInvariant()
    }
    $edges = foreach ($entry in $target.PSObject.Properties) {
        if ($null -ne $entry.Value.dependencies) {
            foreach ($dependency in $entry.Value.dependencies.PSObject.Properties) {
                $source = $entry.Name.Replace('/', ' ').ToLowerInvariant()
                "$source -> $($nodes[$dependency.Name])"
            }
        }
    }
    @{ Nodes = @($nodes.Values); Edges = @($edges) }
}

function Compare-Package($name, $feed, $cache) {
    $directory = Join-Path (Get-Location) "build/stock-$name"
    $null = New-Item -ItemType Directory -Force -Path $directory
    $project = Join-Path $directory 'Demo.csproj'
    @"
<Project Sdk="Microsoft.NET.Sdk">
  <PropertyGroup><TargetFramework>net9.0</TargetFramework><NuGetAudit>false</NuGetAudit></PropertyGroup>
  <ItemGroup><PackageReference Include="Practice27.$name" Version="1.0.0" /></ItemGroup>
</Project>
"@ | Set-Content -LiteralPath $project -Encoding UTF8
    & dotnet restore $project --source $feed --packages $cache --verbosity quiet
    if ($LASTEXITCODE -ne 0) { throw "NuGet restore failed: $name" }
    & dotnet list $project package --include-transitive
    if ($LASTEXITCODE -ne 0) { throw "NuGet list failed: $name" }
    $stock = Read-NugetGraph (Join-Path $directory 'obj/project.assets.json')
    $ours = Read-PlantUml "build/demo/$name.puml"
    if ((Compare-Object $stock.Nodes $ours.Nodes) -or (Compare-Object $stock.Edges $ours.Edges)) {
        throw "Graphs differ for Practice27.$name"
    }
    Write-Output "Practice27.$name = $($ours.Nodes.Count) nodes, $($ours.Edges.Count) edges; exact match"
}

Push-Location (Split-Path -Parent $PSScriptRoot)
try {
    & .\test.bat --http
    if ($LASTEXITCODE -ne 0) { throw 'PackageGraph HTTP test failed' }
    $feed = Join-Path (Get-Location) 'build/stock-feed'
    $cache = Join-Path (Get-Location) 'build/stock-packages'
    $null = New-Item -ItemType Directory -Force -Path $feed
    New-FixturePackages $feed
    foreach ($name in 'App','Text','IO') {
        Compare-Package $name $feed $cache
    }
} finally {
    Pop-Location
}
