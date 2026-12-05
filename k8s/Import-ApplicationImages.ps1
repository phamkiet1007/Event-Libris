#Requires -Version 5.1
param(
    [string]$ClusterName = 'event-libris'
)

$ErrorActionPreference = 'Stop'
$repository = Split-Path -Parent $PSScriptRoot
$node = "k3d-$ClusterName-server-0"
$architecture = docker version --format '{{.Server.Arch}}'
if ($LASTEXITCODE -ne 0 -or -not $architecture) {
    throw 'Could not determine the Docker server architecture.'
}
$platform = "linux/$architecture"
$composeEnv = Join-Path $repository '.env'
$images = docker compose --project-directory $repository --env-file $composeEnv --profile email config --images
if ($LASTEXITCODE -ne 0) {
    throw 'Could not read the Compose image list.'
}
$applicationImages = @($images | Where-Object { $_ -like 'event-libris-local-*' })
if ($applicationImages.Count -eq 0) {
    throw 'No Event-Libris application images were found in the Compose configuration.'
}

# Export only the node platform so containerd does not need other platform manifests.
$archiveName = "event-libris-$([guid]::NewGuid().ToString('N')).tar"
$localArchive = Join-Path ([System.IO.Path]::GetTempPath()) $archiveName
$nodeArchive = "/tmp/$archiveName"
try {
    docker image save --platform $platform --output $localArchive $applicationImages
    if ($LASTEXITCODE -ne 0) {
        throw 'Could not export the application images. Build them with Docker Compose first.'
    }
    docker cp $localArchive "${node}:$nodeArchive"
    if ($LASTEXITCODE -ne 0) {
        throw "Could not copy the application images to $node."
    }
    docker exec $node ctr --namespace k8s.io images import --platform $platform $nodeArchive
    if ($LASTEXITCODE -ne 0) {
        throw "Could not import the application images into $node."
    }
} finally {
    if (Test-Path -LiteralPath $localArchive) {
        Remove-Item -LiteralPath $localArchive
    }
    docker exec $node rm -f $nodeArchive
}
