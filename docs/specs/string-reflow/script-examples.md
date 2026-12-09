# POSIX / Bash File, Archive & Text-Processing Pipelines

- `find /var/log/app -type f -name "*.log" -mtime +14 -exec rm -f {} +`
- `tar -czf /tmp/backup-$(date +%Y%m%d_%H%M%S).tar.gz -C /opt/data ./uploads`
- `grep -rnE "ERROR|FATAL" /var/log/nginx/ | awk '{print $1, $4}' | sort | uniq -c`
- `sed -i 's/^#Port 22/Port 2222/g; s/PermitRootLogin yes/PermitRootLogin no/g' /etc/ssh/sshd_config`
- `awk -F',' '$3 > 100.0 && $5 == "FAILED" { sum += $3; count++ } END { print count, sum }' transactions.csv`
- `rsync -avz --delete --exclude='.git/' --exclude='node_modules/' ./dist/ deploy@10.0.12.4:/var/www/html/`
- `chmod 0750 /opt/service/bin/start.sh && chown -R appuser:appgroup /opt/service`
- `ln -sfn /opt/releases/v2.14.0 /opt/releases/current`
- `du -sh /var/lib/docker/* | sort -hr | head -n 10`
- `cat /etc/os-release | grep -E '^(NAME|VERSION_ID)=' | cut -d'=' -f2 | tr -d '"'`
- `zcat /var/log/syslog.*.gz | grep "Out of memory" | tail -n 50`
- `split -l 50000 -d --additional-suffix=.csv large_export.csv chunk_`
- `diff -u /etc/nginx/nginx.conf /tmp/nginx.conf.new || true`
- `xargs -0 -n 1 -P 4 sha256sum < file_list.null > checksums.txt`
- `tail -n 0 -F /var/log/app/server.log | grep --line-buffered "Started Application"`

# Shell Control Flow, Subshells & Wrapper Invocations (sh -c / bash -c)

- `/bin/bash -c 'set -euo pipefail; source /opt/env.sh && exec java -jar /app/service.jar'`
- `sh -c 'if [ -f /tmp/app.pid ] && kill -0 $(cat /tmp/app.pid) 2>/dev/null; then exit 0; else /opt/bin/daemon; fi'`
- `for f in /data/incoming/*.json; do [ -e "$f" ] || continue; jq -c '.' "$f" >> /data/merged.ndjson; done`
- `while IFS=: read -r user _ uid gid _ home shell; do echo "$user -> $shell"; done < /etc/passwd`
- `export JAVA_OPTS="-Xms512m -Xmx2048m -XX:+UseG1GC" && nohup ./gradlew bootRun > app.log 2>&1 &`
- `trap 'rm -f /tmp/lockfile.$$; exit' INT TERM EXIT`
- `until curl -sf http://localhost:8080/actuator/health > /dev/null; do sleep 2; done`
- `mkdir -p "${BUILD_DIR}/classes" && cp -r "${SRC_DIR}/resources/." "${BUILD_DIR}/classes/"`
- `test -s /var/run/secrets/db_password || { echo "Missing secret" >&2; exit 1; }`
- `env -i PATH=/usr/local/bin:/usr/bin:/bin HOME=/tmp /usr/local/bin/worker --strict`

# Networking, HTTP, SSH & Process/System Inspection Commands

- `curl -sSL -X POST -H "Authorization: Bearer ${API_TOKEN}" -H "Content-Type: application/json" -d '{"status":"ready"}' https://example.com`
- `wget --quiet --tries=3 --timeout=15 -O /tmp/artifact.zip https://example.com`
- `ssh -o StrictHostKeyChecking=no -i ~/.ssh/deploy_key ubuntu@192.168.1.50 "sudo systemctl restart myapp.service"`
- `scp -P 2222 -r ./target/site/ admin@staging.internal:/srv/docs/`
- `ss -tulpn | grep ':8080' | awk '{print $7}'`
- `ps aux | grep '[j]ava.*my-worker' | awk '{print $2}' | xargs -r kill -9`
- `systemctl is-active --quiet postgresql.service || systemctl start postgresql.service`
- `openssl req -x509 -newkey rsa:4096 -keyout key.pem -out cert.pem -days 365 -nodes -subj "/CN=localhost"`
- `dig +short TXT _://example.com @8.8.8.8`
- `iptables -A INPUT -p tcp --dport 443 -m conntrack --ctstate NEW,ESTABLISHED -j ACCEPT`

# Containers, Git, Build Tools & Cloud CLI Commands

- `docker run --rm -v "$(pwd):/workspace" -w /workspace -e CI=true eclipse-temurin:25-jdk ./mvnw test`
- `docker ps --filter "status=running" --format "{{.ID}}\t{{.Names}}\t{{.Status}}"`
- `kubectl get pods -n production -l app=payment-api -o jsonpath='{.items[*].metadata.name}'`
- `kubectl rollout status deployment/frontend-web -n prod --timeout=180s`
- `git log --pretty=format:"%h - %an, %ar : %s" -n 20 --no-merges`
- `git diff --name-only origin/main...HEAD | grep -E '\.java$'`
- `git status --porcelain | awk '{print $2}'`
- `aws s3 sync ./build/ s3://prod-static-assets-bucket/v42/ --delete --cache-control "max-age=31536000"`
- `gcloud compute instances list --filter="status=RUNNING AND zone:(us-central1-a)" --format="value(name,networkInterfaces[0].accessConfigs[0].natIP)"`
- `helm upgrade --install ingress-nginx ingress-nginx/ingress-nginx --namespace ingress --create-namespace --wait`

# PowerShell & Windows CMD Commands

- `powershell.exe -NoProfile -NonInteractive -ExecutionPolicy Bypass -Command "Get-Process | Where-Object { $_.CPU -gt 10 } | Select-Object Name, Id, CPU"`
- `Get-ChildItem -Path C:\Logs -Filter *.log -Recurse | Where-Object { $_.LastWriteTime -lt (Get-Date).AddDays(-30) } | Remove-Item -Force`
- `Invoke-RestMethod -Uri 'https://api.internal' -Method Get -Headers @{ Authorization = "Bearer $env:TOKEN" }`
- `Get-WinEvent -FilterHashtable @{ LogName='Application'; Level=2 } -MaxEvents 25 | ConvertTo-Json -Compress`
- `Test-NetConnection -ComputerName db-prod.corp.local -Port 5432 -InformationLevel Quiet`
- `cmd.exe /c "dir /b /s C:\Projects\*.jar > C:\Temp\jars.txt && findstr /i "snapshot" C:\Temp\jars.txt"`
- `tasklist /FI "IMAGENAME eq java.exe" /FO CSV /NH`
- `wmic logicaldisk get DeviceID,FreeSpace,Size /format:csv`
- `reg query "HKLM\SOFTWARE\JavaSoft\JDK" /s`
- `robocopy C:\Build\Output D:\Deploy\App /MIR /Z /R:3 /W:5 /NP`

# Python CLI One-Liners (python -c "...")

- `python3 -c "import sys, json; data = json.load(sys.stdin); print(data['items'][0]['id'])"`
- `python3 -c "import urllib.request; print(urllib.request.urlopen('http://localhost:8000/health').status)"`
- `python3 -c "import hashlib, pathlib; print(hashlib.sha256(pathlib.Path('bundle.bin').read_bytes()).hexdigest())"`
- `python3 -c "import os, base64; print(base64.urlsafe_b64encode(os.urandom(32)).decode())"`
- `python3 -c "import yaml, json, sys; print(json.dumps(yaml.safe_load(sys.stdin), indent=2))"`
- `python3 -c "import sqlite3; conn = sqlite3.connect('app.db'); print(conn.execute('SELECT count(*) FROM users').fetchone()[0])"`
- `python3 -c "import socket; s = socket.create_connection(('127.0.0.1', 5432), timeout=3); s.close()"`
- `python3 -c "import re, sys; print('\n'.join(re.findall(r'[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}', sys.stdin.read())))"`
- `python3 -c "import csv, json, sys; print(json.dumps(list(csv.DictReader(sys.stdin))))"`
- `python3 -c "import platform, sysconfig; print(f'{platform.system()}-{platform.machine()}-{sysconfig.get_python_version()}')"`

# Embedded Python Scripts (GraalPy, Jython, Py4J, Subprocess & Data/ML Snippets)

- `import pandas as pd; df = pd.read_parquet('/tmp/input.parquet'); df[df['score'] >= 0.85].to_csv('/tmp/filtered.csv', index=False)`
- `import numpy as np; arr = np.frombuffer(raw_bytes, dtype=np.float32); norm = (arr - arr.mean()) / (arr.std() + 1e-8)`
- `from pathlib import Path; files = [str(p) for p in Path('/var/data').rglob('*.json') if p.stat().st_size > 0]`
- `def transform(records): return [{**r, 'full_name': f"{r['first']} {r['last']}".strip()} for r in records if r.get('active')]`
- `import subprocess; res = subprocess.run(['git', 'rev-parse', '--short', 'HEAD'], capture_output=True, text=True, check=True)`
- `import asyncio, aiohttp; async def fetch(url): async with aiohttp.ClientSession() as s: async with s.get(url) as r: return await r.text()`
- `try:\n    payload = json.loads(raw_input)\nexcept json.JSONDecodeError as exc:\n    raise ValueError(f"Invalid JSON: {exc}") from exc`
- `with open('/etc/hosts', 'r', encoding='utf-8') as fh:\n    lines = [line.strip() for line in fh if line.strip() and not line.startswith('#')]`
- `import re; TOKEN_RE = re.compile(r'^(?P<prefix>[A-Z]{2,4})-(?P<num>\d{4,8})$')`
- `from datetime import datetime, timezone; now_iso = datetime.now(timezone.utc).isoformat()`
- `import logging; logging.basicConfig(level=logging.INFO, format='%(asctime)s [%(levelname)s] %(message)s')`
- `class Config:\n    def __init__(self, host: str, port: int = 8080):\n        self.url = f"http://{host}:{port}"`
- `results = {k: sum(v) / len(v) for k, v in grouped_metrics.items() if len(v) > 0}`
- `import xml.etree.ElementTree as ET; root = ET.fromstring(xml_str); ids = [el.attrib['id'] for el in root.findall('.//item')]`
- `import zlib, base64; decompressed = zlib.decompress(base64.b64decode(encoded_payload)).decode('utf-8')`
- `if __name__ == '__main__':\n    import argparse\n    parser = argparse.ArgumentParser()\n    parser.add_argument('--dry-run', action='store_true')`
- `import torch; with torch.no_grad(): logits = model(input_tensor); probs = torch.softmax(logits, dim=-1).tolist()`
- `from collections import Counter; top_tokens = Counter(text.lower().split()).most_common(15)`
- `import os; db_url = os.environ.get('DATABASE_URL', 'postgresql://localhost:5432/dev')`
- `lambda row: (row['priority'] * -1, row['created_at'], row['id'])`
