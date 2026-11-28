from pathlib import Path
import sqlite3,base64,subprocess
root=Path(__file__).resolve().parents[1];out=root/'reports/road-trip-check'
with sqlite3.connect(root/'android/app/src/main/assets/markers.sqlite') as db:
    rows=db.execute('select id,title,county,text,categories from markers').fetchall()
data=out/'history-base64.tsv'
data.write_text('\n'.join(r[0]+'\t'+'\t'.join(base64.b64encode((v or '').encode()).decode() for v in r[1:]) for r in rows))
jdk=next((root/'.tools/jdk').iterdir())/'bin'
subprocess.run([str(jdk/'javac.exe'),'-encoding','UTF-8','-d',str(out),str(root/'android/app/src/main/java/org/pasttracks/ReadableHistory.java'),str(root/'scripts/HistoryReadabilityCheck.java')],check=True)
subprocess.run([str(jdk/'java.exe'),'-cp',str(out),'HistoryReadabilityCheck',str(data),str(out/'reading-guide-audit.txt')],check=True)
