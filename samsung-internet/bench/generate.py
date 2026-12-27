import sys
from pathlib import Path
for n in [1000,10000,100000,500000,1000000]:
    with (Path(sys.argv[1])/f'{n}.txt').open('w') as f:
        for i in range(n):
            print(f'reddit.com/r/Test_{i}' if i%200==0 else
                  f'q{i}.test/a?key=12' if i%200==1 else
                  ('*.' if i%200==2 else '')+f'host{i:07}.test', file=f)
