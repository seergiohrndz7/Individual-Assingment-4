param(
  [int]$N = 512,
  [int[]]$BlockSizes = @(32,64,128),
  [int]$Repeats = 5
)

function Nb([int]$n,[int]$b){ return [int][Math]::Ceiling($n / [double]$b) }

"lang,engine,N,blockSize,workers,run,seconds" | Out-File -Encoding utf8 results_python_512.csv

foreach($b in $BlockSizes){
  $nb = Nb $N $b
  $A = "A_${N}_b${b}.csv"
  $B = "B_${N}_b${b}.csv"
  if(!(Test-Path $A) -or !(Test-Path $B)){
    py python\mm_block_utils.py gen --n $N --block-size $b --out-a $A --out-b $B | Out-Null
  }

  for($r=1; $r -le $Repeats; $r++){
    $t = (Measure-Command {
      py python\local_mapreduce_runner.py --num-blocks $nb --block-size $b $A $B --out "C_py_${N}_b${b}_run${r}.csv" | Out-Null
    }).TotalSeconds

    "python,mapreduce-local,$N,$b,1,$r,$t" | Out-File -Append -Encoding utf8 results_python_512.csv
    Write-Host "Python N=$N b=$b run=$r -> $t s"
  }
}

Write-Host "Saved: results_python_512.csv"
