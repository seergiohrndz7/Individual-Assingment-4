param(
  [int]$N = 512,
  [int[]]$BlockSizes = @(32,64,128),
  [int[]]$Members = @(1,2,3),
  [int]$Repeats = 5
)

function Nb([int]$n,[int]$bs){ return [int][Math]::Ceiling($n / [double]$bs) }

$Jar = ".\target\hz-mm-1.0.0.jar"
if (!(Test-Path $Jar)) {
  Write-Host "Jar not found: $Jar. Run: mvn -DskipTests package" -ForegroundColor Red
  exit 1
}

# Member list (extendable)
$allPorts = @(5701,5702,5703,5704,5705)
$memberList = ($allPorts | ForEach-Object { "127.0.0.1:$_" }) -join ","

# results (overwrite file)
$resultsPath = "..\results_hazelcast_512.csv"
Set-Content -Path $resultsPath -Value "lang,engine,N,blockSize,members,run,seconds" -Encoding utf8

foreach($blockSize in $BlockSizes){
  $numBlocks = Nb $N $blockSize

  # ✅ Keep A/B under ..\python\
  $fileA = "..\python\A_${N}_b${blockSize}.csv"
  $fileB = "..\python\B_${N}_b${blockSize}.csv"

  # generate inputs if missing
  if(!(Test-Path $fileA) -or !(Test-Path $fileB)){
    Write-Host "Generating $fileA and $fileB..."
    py ..\python\mm_block_utils.py gen --n $N --block-size $blockSize --out-a $fileA --out-b $fileB | Out-Null
  }

  foreach($memberCount in $Members){

    # start members
    $procs = @()
    for($i=0; $i -lt $memberCount; $i++){
      $port = $allPorts[$i]
      $args = @(
        "-cp", $Jar,
        "com.example.mm.hz.MemberMain",
        "--port", $port,
        "--members", $memberList
      )
      $p = Start-Process -FilePath "java" -ArgumentList $args -PassThru -WindowStyle Minimized
      $procs += $p
    }

    Start-Sleep -Seconds 4

    # ✅ single temp output to avoid clutter
    $out = "..\C_hz_tmp.csv"

    for($run=1; $run -le $Repeats; $run++){
      Remove-Item $out -ErrorAction SilentlyContinue

      $t = (Measure-Command {
        java -cp $Jar com.example.mm.hz.DriverMain --a $fileA --b $fileB --out $out --block-size $blockSize --num-blocks $numBlocks | Out-Null
      }).TotalSeconds

      $sec = [System.String]::Format([System.Globalization.CultureInfo]::InvariantCulture, "{0:0.000000}", $t)
      $line = "java,hazelcast,$N,$blockSize,$memberCount,$run,$sec"

      Add-Content -Path $resultsPath -Value $line -Encoding utf8

      Write-Host "Hazelcast N=$N b=$blockSize members=$memberCount run=$run -> $t s"
    }

    # stop members
    foreach($p in $procs){
      if (-not $p.HasExited) {
        Stop-Process -Id $p.Id -Force -ErrorAction SilentlyContinue
      }
    }

    Start-Sleep -Seconds 2
  }
}

Write-Host "Saved: $resultsPath"
Write-Host "Done."