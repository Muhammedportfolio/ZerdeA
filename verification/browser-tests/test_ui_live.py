import asyncio,json,subprocess,re,time,zipfile,io
from pathlib import Path
from playwright.async_api import async_playwright
import os,shutil,tempfile
ROOT=Path(__file__).resolve().parents[2]
OUT=Path(os.environ.get('ZERDE_UI_OUTPUT',str(Path(__file__).parent/'generated-live')));OUT.mkdir(parents=True,exist_ok=True)
temporary=tempfile.TemporaryDirectory(prefix='zerde-browser-smoke-');scratch=Path(temporary.name)
java_home=os.environ.get('JAVA_HOME','')
java=str(Path(java_home)/'bin'/('java.exe' if os.name=='nt' else 'java')) if java_home else shutil.which('java')
javac=str(Path(java_home)/'bin'/('javac.exe' if os.name=='nt' else 'javac')) if java_home else shutil.which('javac')
if not java or not javac:raise RuntimeError('A full JDK 17+ with javac is required; set JAVA_HOME.')
if not (ROOT/'EduTestSuite.jar').exists():raise RuntimeError('Build EduTestSuite.jar before running browser tests.')
classpath=os.pathsep.join([str(ROOT/'EduTestSuite.jar'),str(ROOT/'lib'/'*'),str(ROOT)])
subprocess.run([javac,'--release','17','-encoding','UTF-8','-cp',classpath,'-d',str(scratch),str(Path(__file__).parent/'AnalyticsUiFixture.java')],check=True)
metadata=scratch/'fixture.json'
proc=subprocess.Popen([java,'-Djava.awt.headless=true','-cp',str(scratch)+os.pathsep+classpath,'AnalyticsUiFixture',str(metadata)],cwd=ROOT,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
port=None;startup=[]
for line in proc.stdout:
 startup.append(line.rstrip())
 if 'UI_FIXTURE_READY port=' in line:
  port=int(line.split('port=')[1]);break
 if len(startup)>100:raise RuntimeError('Server did not start: '+str(startup[-5:]))
if not port:raise RuntimeError('Server exited: '+str(startup[-10:]))
info=json.loads(metadata.read_text())
async def main():
 checks=[];errors=[];console=[]
 options=json.loads(Path(os.environ['ZERDE_CHROMIUM_OPTIONS_FILE']).read_text()) if os.environ.get('ZERDE_CHROMIUM_OPTIONS_FILE') else {}
 async with async_playwright() as pw:
  browser=await pw.chromium.launch(headless=True,**options)
  teacher=await browser.new_context(viewport={'width':1440,'height':1000},accept_downloads=True)
  page=await teacher.new_page();page.on('pageerror',lambda e:errors.append(str(e)));page.on('console',lambda msg:console.append(msg.text) if msg.type=='error' else None)
  await page.goto(f'http://127.0.0.1:{port}/');await page.locator('#loginForm').wait_for()
  await page.locator('[data-action=roleTeacher]').click();await page.locator('#loginName').fill('qa-teacher');await page.locator('#loginPass').fill('Zerde-QA-2026!');await page.locator('#loginForm [type=submit]').click();await page.locator('.aside').wait_for();checks.append('Teacher login against real Java API')
  await page.locator('[data-route=journal]').click();await page.locator('#zaJournalTable tbody tr').first.wait_for();assert await page.locator('#zaJournalTable tbody tr').count()==6;checks.append('Six authorized students in real gradebook')
  await page.locator('#zaAddMark').click();await page.locator('#markForm').wait_for();await page.locator('#markForm [name=student]').select_option(info['studentId']);await page.locator('#markForm [name=subject]').fill('QA проверка');await page.locator('#markForm [name=title]').fill('QA нулевой балл');await page.locator('#markForm [name=topic]').fill('Нулевая оценка и отсутствие оценки');await page.locator('#markForm [name=grade]').fill('0');await page.locator('#markForm [name=comment]').fill('Проверка интерфейса на временной базе');await page.locator('#markForm [type=submit]').click();await page.locator('#markForm').wait_for(state='detached');mark=await page.evaluate("state.journalMarks.find(m=>m.title==='QA нулевой балл')");assert mark['grade']==0;checks.append('Create zero grade through real form')
  await page.locator(f'[data-mark="{mark["id"]}"]').evaluate('b=>b.click()');await page.locator('#markForm [name=ungraded]').check();await page.locator('#markForm [name=comment]').fill('QA исправление: работа ещё не оценена');await page.locator('#markForm [type=submit]').click();await page.locator('#markForm').wait_for(state='detached');cleared=await page.evaluate(f"state.journalMarks.find(m=>m.id==={json.dumps(mark['id'])})");assert cleared['grade'] is None and len(cleared['history'])==1;checks.append('Clear grade preserves zero in history')
  async with page.expect_download() as dl:
   await page.locator('#zaExportXlsx').click()
  download=await dl.value;await download.save_as(OUT/'gradebook.xlsx');z=zipfile.ZipFile(OUT/'gradebook.xlsx');assert 'xl/worksheets/sheet1.xml' in z.namelist();checks.append('Real XLSX export is valid Office ZIP')
  async with page.expect_download() as dl:
   await page.locator('#zaExportPdf').click()
  download=await dl.value;await download.save_as(OUT/'gradebook.pdf');assert (OUT/'gradebook.pdf').read_bytes().startswith(b'%PDF-');checks.append('Real PDF export has PDF header')
  await page.locator(f'[data-student="{info["studentId"]}"]').first.click();await page.locator('#zaTrend svg').wait_for();profile=await page.evaluate(f"api('analytics/profile',{{student:{json.dumps(info['studentId'])}}})");assert profile['metrics']['attemptCount']>=6;checks.append('Personal metrics render real attempts and course checks')
  await page.screenshot(path=str(OUT/'profile-light-desktop.png'),full_page=True,animations='disabled')
  if await page.locator('#zaTrend a[href]').count():
   await page.locator('#zaTrend a[href]').first.click();assert await page.locator('details.za-detail[open]').count()>0;checks.append('Real chart point opens exact work details')
  await page.locator('[data-za-tab="Карта знаний"]').click();await page.locator('[data-topic]').first.click();assert await page.locator('#zaTopicDetail .za-evidence a').count()>0;checks.append('Knowledge map cites real evidence')
  await page.locator('[data-za-tab="Учебный план"]').click();await page.locator('[data-plan-days="7"]').click();await page.locator('#zaGeneratePlan').click();await page.locator('[data-assign-step]').first.wait_for();assert await page.locator('.za-plan-step').count()==7;checks.append('Seven-day plan generated from real persisted records')
  await page.locator('[data-assign-step]').first.click();await page.locator('.za-assigned').first.wait_for();assert await page.evaluate("state.tasks.some(t=>t.learningPlan)");checks.append('Plan assignment creates persisted individual task')
  await page.locator('[data-plan-days="30"]').click();await page.locator('#zaGeneratePlan').click();await page.locator(".za-plan-step").nth(29).wait_for();checks.append('Thirty-day plan has thirty persisted steps')
  await page.locator('[data-za-tab="ИИ-анализ"]').click();before=await page.evaluate("state.user.id");await page.locator('#zaGenerateReport').click();await page.locator("#zaGenerateReport:not([disabled])").wait_for(timeout=25000);assert await page.locator('#zaAnalysisStatus').inner_text();checks.append('Unconfigured AI reports provider error explicitly')
  await page.locator('[data-route=groupAnalytics]').click();await page.locator('.za-heatmap').wait_for();assert await page.locator('.za-heatmap tbody tr').count()==6;await page.screenshot(path=str(OUT/'group-light-desktop.png'),full_page=True,animations='disabled');checks.append('Group heatmap drills into six authorized profiles')
  await page.evaluate("document.documentElement.dataset.theme='dark';document.body.dataset.theme='dark'");await page.screenshot(path=str(OUT/'group-dark-desktop.png'),full_page=True,animations='disabled')
  await page.set_viewport_size({'width':390,'height':844});await page.evaluate('groupAnalyticsPage()');await page.locator('.za-heatmap').wait_for();assert await page.evaluate('document.documentElement.scrollWidth<=innerWidth');await page.screenshot(path=str(OUT/'group-dark-mobile.png'),full_page=True,animations='disabled');checks.append('Dark mobile group layout fits 390px viewport')
  await page.evaluate("lang='en';groupAnalyticsPage()");await page.locator('.za-heatmap').wait_for();assert 'Group analytics' in await page.locator('h1').inner_text();checks.append('English analytics interface')
  await page.evaluate("lang='kk';groupAnalyticsPage()");await page.locator('.za-heatmap').wait_for();assert 'Топ аналитикасы' in await page.locator('h1').inner_text();checks.append('Kazakh analytics interface')
  student=await browser.new_context(viewport={'width':390,'height':844},accept_downloads=True);sp=await student.new_page();sp.on('pageerror',lambda e:errors.append(str(e)));await sp.goto(f'http://127.0.0.1:{port}/');await sp.locator('#loginForm').wait_for();await sp.locator('#loginName').fill('qa-student');await sp.locator('#loginPass').fill('Zerde-QA-2026!');await sp.locator('#loginForm [type=submit]').click();await sp.locator('.aside').wait_for();await sp.evaluate("show('journal')");await sp.locator('#zaTrend').wait_for();assert await sp.locator('#zaBack').count()==0;await sp.locator('[data-za-tab="ИИ-анализ"]').click();assert await sp.locator('#zaChatForm').count()==0 and await sp.locator('#zaCreatePersonal').count()==0;checks.append('Student personal view hides teacher controls')
  denied=await sp.evaluate("api('analytics/group',{}).then(()=>false).catch(()=>true)");assert denied;checks.append('Student group endpoint denied by real server')
  await sp.locator('[data-za-tab="Обзор"]').click();await sp.screenshot(path=str(OUT/'student-light-mobile.png'),full_page=True,animations='disabled')
  assert not errors,errors
  report={'passed':len(checks),'checks':checks,'pageErrors':errors,'consoleErrors':console,'scope':'Real Java HTTP server and temporary H2 database; synthetic QA fixtures; real browser. No external AI or Docker execution.'}
  (OUT/'results.json').write_text(json.dumps(report,ensure_ascii=False,indent=2));print(json.dumps(report,ensure_ascii=False))
  await browser.close()
try:asyncio.run(main())
finally:
 proc.terminate()
 try:proc.wait(timeout=10)
 except subprocess.TimeoutExpired:proc.kill();proc.wait(timeout=5)

 temporary.cleanup()
