mkdir -p out; python3 prep.py; python3 serve.py > out/server.txt 2>&1 &
xcrun simctl list runtimes > out/runtimes.txt; xcrun simctl list devices available | grep -E 'iOS|iPad' > out/devices.txt
python3 - > ids.txt <<'P'
import json,subprocess
d=json.loads(subprocess.check_output(['xcrun','simctl','list','-j','devices','available']))['devices']
for k,v in d.items():
    p=[x for x in v if 'iPad' in x['name']]
    if 'iOS' in k and p:
        x=next((x for x in p if '(A16)' in x['name'] or '10th' in x['name']),p[0]); print(k.split('.')[-1],x['udid'])
P
cat ids.txt; sleep 2
while read -r os id; do
  echo "== $os" >> out/server.txt
  xcrun simctl boot $id; xcrun simctl bootstatus $id -b > /dev/null
  xcrun simctl openurl $id http://127.0.0.1:8123/t.html || (sleep 10; xcrun simctl openurl $id http://127.0.0.1:8123/t.html)
  sleep 15; xcrun simctl io $id screenshot out/$os-15.png; sleep 25; xcrun simctl io $id screenshot out/$os-40.png
  xcrun simctl shutdown $id
done < <(tail -3 ids.txt)
