/*
 * Учебное описание ZerdeAI (RU).
 * Интерфейс курсов: каталог, редактор, генерация модулей, подготовка и проверка эталона, уроки, отправка решения и скачивание сертификата. Проценты освоения получает от сервера.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
/* Course workspace: all metrics are derived from server learning evidence. No CDN dependencies. */
(function(){
'use strict';
const previous=renderLearningCourses;
let selected='',area='mine',tab='overview',lessonId='',owner='';
const drafts=new Map(),results=new Map(),viewedRequests=new Set();
const L={
 title:['Курсы','Курстар','Courses'],subtitle:['Учитесь, практикуйтесь и подтверждайте знания','Оқыңыз, жаттығыңыз және біліміңізді растаңыз','Learn, practise and demonstrate your knowledge'],
 mine:['Мои курсы','Менің курстарым','My courses'],catalog:['Все доступные','Барлық қолжетімді','All available'],recommended:['Продолжить обучение','Оқуды жалғастыру','Continue learning'],done:['Освоенные','Меңгерілген','Mastered'],certs:['Сертификаты','Сертификаттар','Certificates'],builder:['Конструктор','Құрастырушы','Builder'],
 overview:['Обзор','Шолу','Overview'],lessons:['Уроки','Сабақтар','Lessons'],practice:['Практика','Практика','Practice'],tests:['Проверка знаний','Білімді тексеру','Knowledge checks'],project:['Проект','Жоба','Project'],students:['Студенты','Студенттер','Students'],analytics:['Статистика обучения','Оқу статистикасы','Learning statistics'],
 total:['Всего курсов','Барлық курс','Total courses'],people:['Студентов','Студенттер','Students'],verified:['Подтверждённое освоение','Расталған меңгеру','Verified mastery'],viewed:['Просмотрено уроков','Қаралған сабақтар','Lessons viewed'],attempts:['Попытки','Талпыныстар','Attempts'],issued:['Подтверждённых сертификатов','Расталған сертификаттар','Verified certificates'],
 all:['Все форматы','Барлық пішім','All formats'],mixed:['Смешанный','Аралас','Mixed'],text:['Текстовый','Мәтіндік','Text'],video:['Видео','Бейне','Video'],newest:['Сначала новые','Жаңалары алдымен','Newest first'],byProgress:['По освоению','Меңгеру бойынша','By mastery'],byName:['По названию','Атауы бойынша','By title'],search:['Поиск по курсам','Курстарды іздеу','Search courses'],create:['Создать курс','Курс жасау','Create course'],edit:['Редактировать курс','Курсты өңдеу','Edit course'],preview:['Предпросмотр уроков','Сабақтарды алдын ала қарау','Preview lessons'],continue:['Продолжить','Жалғастыру','Continue'],
 published:['Опубликовано','Жарияланды','Published'],draft:['Черновик','Жоба нұсқасы','Draft'],modules:['модулей','модуль','modules'],lessonCount:['уроков','сабақ','lessons'],noCourses:['Подходящих курсов пока нет.','Сәйкес курстар әзірге жоқ.','No matching courses yet.'],noData:['Недостаточно данных','Деректер жеткіліксіз','Insufficient evidence'],
 about:['О курсе','Курс туралы','About this course'],outcomes:['Темы обучения','Оқу тақырыптары','Learning topics'],readExplanation:['Изучение материалов и подтверждение знаний считаются отдельно.','Материалдарды оқу мен білімді растау бөлек есептеледі.','Viewing materials and demonstrating knowledge are measured separately.'],certRule:['Сертификат доступен после всех обязательных проверок, итогового экзамена и проекта с автотестами.','Сертификат барлық міндетті тексерулерден, қорытынды емтиханнан және автотесттері бар жобадан кейін беріледі.','A certificate requires all mandatory checks, the final exam and a project with automated tests.'],noCertRule:['В этом курсе пока нет полного набора проверок для сертификата.','Бұл курста сертификатқа қажетті тексерулер толық емес.','This course does not yet include the complete assessment set for certification.'],
 required:['Обязательная проверка','Міндетті тексеру','Required assessment'],optional:['Дополнительное задание','Қосымша тапсырма','Optional task'],exam:['Итоговый экзамен','Қорытынды емтихан','Final exam'],read:['Отметить изученным','Оқылды деп белгілеу','Mark as studied'],readDone:['Материал изучен','Материал оқылды','Material studied'],answer:['Ваш ответ','Сіздің жауабыңыз','Your answer'],submit:['Проверить решение','Шешімді тексеру','Check solution'],checking:['Проверяем…','Тексерілуде…','Checking…'],passed:['Зачтено','Қабылданды','Passed'],retry:['Нужно исправить','Түзету қажет','Needs revision'],
 locked:['Сначала пройдите предыдущую обязательную проверку.','Алдымен алдыңғы міндетті тексеруден өтіңіз.','Complete the previous required assessment first.'],noType:['Уроков этого типа пока нет.','Бұл түрдегі сабақтар әзірге жоқ.','No lessons of this type yet.'],objective:['Цель урока','Сабақ мақсаты','Learning objective'],example:['Разобранный пример','Талданған мысал','Worked example'],criteria:['Критерии результата','Нәтиже критерийлері','Success criteria'],theory:['Теория','Теория','Theory'],
 code:['Код решения','Шешім коды','Solution code'],input:['Входные данные','Кіріс деректері','Input'],run:['Запустить код','Кодты іске қосу','Run code'],running:['Выполняется…','Орындалуда…','Running…'],console:['Консоль','Консоль','Console'],emptyConsole:['Результат запуска появится здесь','Іске қосу нәтижесі осында көрсетіледі','Run output appears here'],sandbox:['Код выполняется на сервере в изолированном Docker. Запуск не изменяет оценку.','Код серверде оқшауланған Docker ішінде орындалады. Іске қосу бағаны өзгертпейді.','Code runs in isolated Docker on the server. Running code does not change your grade.'],noOutput:['Программа завершилась без вывода','Бағдарлама шығыссыз аяқталды','Program completed without output'],runError:['Ошибка выполнения','Орындау қатесі','Execution error'],timeout:['Превышен лимит времени','Уақыт шегі асылды','Time limit exceeded'],checkLabel:['Тест','Тест','Test'],
 tutor:['ИИ-преподаватель','ЖИ оқытушы','AI tutor'],tutorPrompt:['Что объяснить?','Нені түсіндіру керек?','What would you like explained?'],hint:['Получить подсказку','Кеңес алу','Get a hint'],hintHelp:['ИИ помогает разобраться и не получает скрытые ответы. Требуется настроенный провайдер.','ЖИ түсінуге көмектеседі және жасырын жауаптарды алмайды. Провайдерді баптау қажет.','The tutor guides understanding without hidden answers. A configured provider is required.'],
 history:['История попыток','Талпыныстар тарихы','Attempt history'],noHistory:['Попыток пока нет.','Талпыныстар әзірге жоқ.','No attempts yet.'],oldVersion:['Предыдущая версия','Алдыңғы нұсқа','Previous revision'],currentVersion:['Текущая версия','Ағымдағы нұсқа','Current revision'],details:['Подробности','Толығырақ','Details'],myAnalysis:['Моя аналитика','Менің талдауым','My analytics'],noStudents:['Назначенных студентов пока нет.','Тағайындалған студенттер әзірге жоқ.','No assigned students yet.'],module:['Модуль','Модуль','Module'],passedCount:['Зачтено / требуется','Қабылданды / қажет','Passed / required'],errors:['С ошибками','Қателері бар','With errors'],evidenceOnly:['Статистика по сохранённым попыткам текущей версии уроков.','Сабақтардың ағымдағы нұсқасындағы сақталған талпыныстар статистикасы.','Statistics use saved attempts for the current lesson revisions.'],
 download:['Скачать PDF','PDF жүктеу','Download PDF'],archive:['Архивный сертификат','Мұрағаттық сертификат','Archived certificate'],archiveNotice:['Архивный документ не содержит проверяемых подтверждений нового формата.','Мұрағаттық құжатта жаңа пішімдегі расталған дәлелдер жоқ.','This archived document has no verifiable evidence in the new format.'],noCerts:['Сертификатов пока нет. Завершите обязательные проверки курса.','Сертификаттар әзірге жоқ. Курстың міндетті тексерулерін аяқтаңыз.','No certificates yet. Complete the required course assessments.'],
 lessonLanguage:['Язык новых уроков','Жаңа сабақтар тілі','Language of new lessons'],develop:['Создать уроки и проверки по плану','Жоспар бойынша сабақтар мен тексерулер жасау','Develop lessons and checks from outline'],developing:['Готовится урок','Сабақ дайындалуда','Developing lesson'],planFirst:['Сначала добавьте разделы и уроки в план.','Алдымен жоспарға бөлімдер мен сабақтар қосыңыз.','Add modules and lessons to the outline first.'],allChecks:['У всех уроков уже есть проверка.','Барлық сабақтарда тексеру бар.','All lessons already have an assessment.'],review:['Проверьте теорию, примеры и ключи ответов перед публикацией. Публикация фиксирует ваше утверждение.','Жариялау алдында теорияны, мысалдарды және жауаптарды тексеріңіз. Жариялау сіздің бекітуіңізді тіркейді.','Review theory, examples and answer keys before publishing. Publication records your approval.'],save:['Сохранить курс','Курсты сақтау','Save course'],saved:['Курс сохранён','Курс сақталды','Course saved'],saveDraft:['Сохранить черновик','Жобаны сақтау','Save draft'],starter:['Стартовый шаблон','Бастапқы үлгі','Starter template'],question:['Условие задания','Тапсырма шарты','Assessment prompt'],expected:['Ожидаемый ответ','Күтілетін жауап','Expected answer'],testEditor:['Автотесты JSON: input и expected','Автотесттер JSON: input және expected','Automated tests JSON: input and expected'],topic:['Тема для карты знаний','Білім картасының тақырыбы','Knowledge map topic'],kind:['Тип проверки','Тексеру түрі','Assessment type'],regular:['Обычная проверка','Қалыпты тексеру','Regular check'],videoLink:['Видео урока (HTTPS)','Сабақ бейнесі (HTTPS)','Lesson video (HTTPS)'],codeLanguage:['Язык программирования','Бағдарламалау тілі','Programming language'],invalidTests:['Автотесты должны быть JSON-массивом объектов с input и expected.','Автотесттер input және expected бар JSON нысандар массиві болуы керек.','Tests must be a JSON array of objects containing input and expected.'],versionNote:['Изменение содержания или проверки требует повторного подтверждения знаний по новой версии.','Мазмұнды немесе тексеруді өзгерту жаңа нұсқа бойынша білімді қайта растауды талап етеді.','Changing content or assessments requires new evidence for the updated revision.'],assignStudents:['Назначить отдельным студентам','Жеке студенттерге тағайындау','Assign to individual students']
};
const tr=k=>(L[k]||[k,k,k])[lang==='kk'?1:lang==='en'?2:0],txt=k=>esc(tr(k));
const lessons=c=>(c.sections||[]).flatMap(s=>s.lessons||[]),fmt=n=>n==null?'—':n+'%';
const dateLabel=v=>new Date(Number(v)).toLocaleString(lang==='kk'?'kk-KZ':lang==='en'?'en-GB':'ru-RU');
const isCode=l=>!!l.coding||!!(l.tests||[]).length;
const assessed=l=>!!l.question,mandatory=l=>assessed(l)&&l.required!==false;
function cover(c){const name=c.title.toLowerCase(),kind=name.includes('c++')?'cpp':name.includes('java')?'java':name.includes('python')?'python':'other';return '<span class="lms-cover '+kind+'" aria-hidden="true">'+({cpp:'C++',java:'Java',python:'Py',other:'〈/〉'}[kind])+'</span>';}
function bar(n,label){return '<progress max="100" value="'+(n||0)+'" aria-label="'+esc(label||tr('verified'))+'"></progress>';}
function highlight(source){
 const re=/(\/\/[^\n]*|#[^\n]*|\/\*[\s\S]*?\*\/|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|\b(?:class|public|private|static|void|int|long|double|float|char|boolean|if|else|for|while|return|new|import|try|catch|throw|def|print|range|in|True|False|None|and|or|not|const|auto|std|include)\b|\b\d+(?:\.\d+)?\b)/g;
 let html='',last=0,m;while((m=re.exec(source))){html+=esc(source.slice(last,m.index));let c=/^(\/\/|\/\*|#)/.test(m[0])?'comment':/^['"]/.test(m[0])?'string':/^\d/.test(m[0])?'number':'keyword';html+='<span class="syntax-'+c+'">'+esc(m[0])+'</span>';last=m.index+m[0].length;}return html+esc(source.slice(last))+'\n';
}
/* Пояснение RU: Помогает интерфейсу обнаружить изменение содержимого проверки. Сервер независимо проверяет audit-токен и подпись. */
function validationFingerprint(lesson){return JSON.stringify([lesson.question,lesson.language,lesson.tests,String(lesson.referenceSolution||'').replaceAll('\r\n','\n')]);}
/* Пояснение RU: Организует подготовку или проверку программной практики через серверные методы и показывает подробности результата. */
async function verifyPractice(lesson,notify=()=>{}){
 if(!String(lesson.referenceSolution||'').trim()){
   notify('ИИ готовит эталон для существующей задачи');
   const reference=await api('course/reference',{lesson});
   lesson.referenceSolution=reference.referenceSolution;
   lesson.validationRequired=true;lesson.testValidation='';
 }
 let result;
 for(let attempt=0;attempt<3;attempt++){
  notify(attempt?'Повторная проверка эталона '+attempt+'/2':'Проверка эталона в Docker');
  result=await api('course/validate-tests',{lesson});
  lesson.testValidation=result.valid?result.token:'';if(result.valid)lesson.validationFingerprint=validationFingerprint(lesson);
  lesson.validationMessage=result.passed+'/'+result.total+' · '+(result.valid?'Эталон прошёл тесты':'Есть расхождения эталона и тестов');
  lesson.validationDetails=result.details;
  if(result.valid)return result;
  if(attempt<2){
   notify('ИИ исправляет расхождения · попытка '+(attempt+1)+'/2');
   const originalId=lesson.id,fixed=await api('course/repair-tests',{lesson,details:result.details});
   Object.assign(lesson,fixed,{id:originalId,testValidation:'',validationRequired:true});
  }
 }
 return result;
}
/* Пояснение RU: Выбирает способ отображения разрешённой видеоссылки урока. */
function lessonVideo(value){
 if(!value)return '';
 let url;try{url=new URL(value.trim());}catch(e){return '<p>Некорректная ссылка на видео</p>';}
 if(url.protocol!=='https:')return '<p>Для видео нужна HTTPS-ссылка.</p>';
 const host=url.hostname.toLowerCase();let embed='',id='';
 if(['youtube.com','www.youtube.com','m.youtube.com','youtu.be','www.youtube-nocookie.com'].includes(host)){
  id=host==='youtu.be'?url.pathname.slice(1).split('/')[0]:url.searchParams.get('v')||url.pathname.match(/^\/(?:embed|shorts|live)\/([^/]+)/)?.[1]||'';
  if(/^[A-Za-z0-9_-]{11}$/.test(id))embed='https://www.youtube-nocookie.com/embed/'+id;
 }else if(['vimeo.com','www.vimeo.com','player.vimeo.com'].includes(host)){
  id=url.pathname.match(/(?:^|\/)([0-9]+)\/?$/)?.[1];if(id)embed='https://player.vimeo.com/video/'+id+(url.searchParams.get('h')?'?h='+encodeURIComponent(url.searchParams.get('h')):'');
 }
 const direct=/\.(mp4|webm|ogv|ogg)$/i.test(url.pathname);
 const hint=lang==='kk'?'Бейне ашылмаса, сілтемені браузерде ашыңыз.':lang==='en'?'If playback fails, open the video link in your browser.':'Если видео не запускается, откройте ссылку в браузере. Для файла используйте прямую ссылку MP4 или WebM.';
 return '<section class="lms-video">'+(embed?'<iframe src="'+esc(embed)+'" title="Видео урока" loading="lazy" allow="fullscreen; picture-in-picture; encrypted-media" referrerpolicy="strict-origin-when-cross-origin" allowfullscreen></iframe>':direct?'<video controls playsinline preload="metadata" src="'+esc(url.href)+'"></video>':'')+'<p>'+esc(hint)+'</p><a href="'+esc(url.href)+'" target="_blank" rel="noopener noreferrer">'+(lang==='kk'?'Бейнені ашу':lang==='en'?'Open video':'Открыть видео')+'</a><p class="lms-video-error" role="status" hidden></p></section>';
}
function javaModules(){
 const definitions=[
 ['Ввод и вычисления','Переменные и ввод','Scanner читает числа методом nextInt(). Сохраните ввод в переменную int n. Выражение n * 2 удваивает значение.','Какое число выведет System.out.println(7 * 2 + 1)?','15'],
 ['Условия','Ветвление','Условие if (n % 2 == 0) истинно, когда остаток от деления на два равен нулю. Ветвь else выполняется при ложном условии.','Сколько раз сработает условие n % 2 == 0 для чисел от 1 до 6 включительно?','3'],
 ['Циклы','Сумма последовательности','Цикл for (int i=1; i<=n; i++) перебирает числа от 1 до n. Заведите сумматор до цикла и обновляйте его внутри.','Прочитайте целое n от 0 до 1000 и выведите сумму от 1 до n. Пример: 4 → 10.',null,[['0','0'],['4','10'],['10','55'],['1000','500500']]],
 ['Итоговый проект','Анализ температур','Счётчик хранит число совпадений, а сумматор — сумму. Проверьте программу на отрицательных, нулевых и положительных значениях.','Прочитайте n, затем n целых температур. Выведите через пробел количество положительных температур и сумму этих температур. Пример: 3 -2 0 5 → 1 5.',null,[['3 -2 0 5','1 5'],['2 -7 -2','0 0'],['4 3 7 -1 2','3 12']]]];
 return definitions.map((d,i)=>({id:'java-module-'+i,title:d[0],lessons:[{id:'java-lesson-'+i,title:d[1],type:'text',content:d[2],question:d[3],expected:d[4]||'',language:'Java',project:i===3,tests:(d[5]||[]).map(v=>({input:v[0],expected:v[1]}))}]}));
}
function cppModules(){
 const units=[
  ["Первая программа","std::cout << 2+3; выводит 5. Подключите <iostream> и поместите инструкцию в int main().","Что выведет std::cout << 6*7;?","42","Выведите слово Start.",[["","Start"]]],
  ["Переменные и типы данных","int хранит целые числа. Для больших произведений используйте long long, например long long area=12LL*5;","Что вернёт целочисленное выражение 11/4?","2","Прочитайте стороны прямоугольника от 1 до 100000 и выведите площадь.",[["2 7","14"],["100000 100000","10000000000"]]],
  ["Ввод и вывод","std::cin >> a >> b читает два значения через пробел или перенос строки. std::cout << b выводит второе.","Что окажется в b при вводе 4 9?","9","Введите часы и минуты, выведите число минут с полуночи.",[["0 0","0"],["13 45","825"],["23 59","1439"]]],
  ["Условия","if (x>0) проверяет знак, else обрабатывает остальные случаи. Сравнение на равенство записывается ==.","Какое x делает истинным x==0?","0","Выведите знак введённого целого числа: -1, 0 или 1.",[["-7","-1"],["0","0"],["8","1"]]],
  ["Циклы","for (int i=0;i<n;++i) выполняет тело n раз. Для накопления суммы объявите переменную до цикла.","Сколько итераций при n=4?","4","Для n от 0 до 1000 выведите сумму квадратов от 1 до n.",[["0","0"],["3","14"],["5","55"]]],
  ["Массивы и строки","std::string хранит строку. Индексы начинаются с нуля. Для строки abc выражение s[1] даёт символ b.","Какой индекс у третьего символа?","2","Дано слово из строчных латинских букв. Выведите число букв a.",[["abc","1"],["zzz","0"],["banana","3"]]],
  ["Функции","Функция принимает аргументы и возвращает результат. int twice(int x){return x+x;} возвращает удвоенное число.","Что вернёт twice(8)?","16","Напишите функцию минимума двух чисел и с её помощью выведите минимум трёх введённых чисел.",[["8 1 5","1"],["-4 3 -7","-7"],["2 2 2","2"]]],
  ["Основы ООП","Класс объединяет состояние и поведение. В struct Counter { int n=0; void inc(){++n;} }; метод inc изменяет поле объекта.","Чему равно n после двух вызовов inc()?","2","Создайте класс счёта с начальным балансом 0. Введите n и n изменений баланса, выведите остаток.",[["0","0"],["3 10 -4 2","8"],["2 -7 3","-4"]]],
  ["Итоговый проект","Соберите анализатор оценок. Разделите ввод, подсчёт и вывод на функции. Проверьте пустой список и граничную оценку.","Сколько оценок достигли порога 50 в списке 49 50 100?","2","Введите n (0…100) и n оценок от 0 до 100. Выведите число оценок от 50 и целую часть среднего. Для пустого списка выведите 0 0.",[["0","0 0"],["3 49 50 100","2 66"],["4 0 0 0 0","0 0"]]]
 ];
 return units.map(([title,content,quiz,expected,question,cases],i)=>({id:'cpp-m'+i,title,lessons:[
 {id:'cpp-q'+i,title:'Разбор и проверка · '+title,type:'text',content,question:quiz,expected,language:'C++'},
 {id:'cpp-p'+i,title:'Практикум · '+title,type:'text',content:'Напишите программу на C++ и проверьте граничные случаи.',question,language:'C++',project:i===8,tests:cases.map(([input,expected])=>({input,expected}))}]}));
}
function templateExample(lesson,language){
 if(language==='Java'){
  if(lesson.id==='java-lesson-0')return 'import java.util.Scanner;\npublic class Main {\n public static void main(String[] args) {\n  Scanner scanner = new Scanner(System.in);\n  int n = scanner.nextInt();\n  System.out.println(n * 2);\n }\n}\nПри вводе 6 выводится 12.';
  if(lesson.id==='java-lesson-1')return 'int n = 8;\nif (n % 2 == 0) {\n System.out.println("Чётное");\n} else {\n System.out.println("Нечётное");\n}';
  return 'int count = 0;\nfor (int value : new int[]{-3, 0, 7}) {\n if (value > 0) count++;\n}\nSystem.out.println(count); // 1';
 }
 return lesson.content;
}
function fullTemplate(factory,codeLanguage){
 const sections=factory();
 sections.push({id:'final-'+codeLanguage,title:tr('exam'),lessons:[{id:'exam-'+codeLanguage,title:tr('exam'),content:lang==='kk'?'Айнымалыларды, шарттар мен циклдерді қайталаңыз.':lang==='en'?'Review variables, conditions and loops.':'Повторите переменные, условия и циклы.',question:lang==='kk'?'1-ден 5-ке дейінгі бүтін сандардың қосындысы неге тең?':lang==='en'?'What is the sum of integers from 1 through 5?':'Чему равна сумма целых чисел от 1 до 5 включительно?',expected:'15',finalExam:true,language:codeLanguage}]});
 return sections.map(section=>({...section,lessons:section.lessons.map(l=>({...l,topic:l.topic||section.title,objective:l.objective||('Применить тему «'+section.title+'» и обосновать решение задания.'),criteria:l.criteria||(l.tests&&l.tests.length?'Программа компилируется и проходит все автоматические тесты, включая граничные случаи.':'Ответ верен. Студент может объяснить ход вычислений.'),example:l.example||templateExample(l,codeLanguage)}))}));
}
window.openCourseFromAnalytics=function(courseId,targetLesson){
 if(!state||!(state.courses||[]).some(c=>c.id===courseId)){toast(tr('noCourses'),true);return;}
 owner=state.user.id;selected=courseId;lessonId=targetLesson||'';area='mine';tab=targetLesson?'lessons':'overview';show('courses');
};
const originalSections=courseBuilderSections,originalRead=readCourseDraft;
courseBuilderSections=function(){
 const el=document.createElement('div');el.innerHTML=originalSections();
 el.querySelectorAll('.course-builder-lesson').forEach(box=>{
  const k=box.querySelector('[data-course-lesson-title]').dataset.courseLessonTitle,[si,li]=k.split('|').map(Number),l=courseDraftSections[si].lessons[li];if(l.testValidation&&!l.validationFingerprint)l.validationFingerprint=validationFingerprint(l);
  const field=(label,attr,value,multi)=>'<label>'+txt(label)+(multi?'<textarea':'<input')+' data-lms-'+attr+'="'+k+'"'+(multi?'>'+esc(value||'')+'</textarea>':' value="'+esc(value||'')+'">')+'</label>';
  box.insertAdjacentHTML('beforeend','<button type="button" data-fill-lesson="'+k+'">'+(lang==='kk'?'Бос өрістерді ЖИ арқылы толтыру':lang==='en'?'Fill missing fields with AI':'Заполнить пустые поля урока с ИИ')+'</button><output data-fill-status="'+k+'" role="status"></output><div class="lms-builder-fields">'+field('topic','topic',l.topic)+field('objective','objective',l.objective)+field('example','example',l.example,true)+field('criteria','criteria',l.criteria,true)+field('question','question',l.question,true)+field('expected','expected',l.expected)+((l.tests||[]).length?'<label>'+(lang==='en'?'Reference solution (teacher only)':'Эталонное решение (только для преподавателя)')+'<textarea rows="8" data-lms-referenceSolution="'+k+'">'+esc(l.referenceSolution||'')+'</textarea></label><button type="button" data-generate-reference="'+k+'">'+(lang==='en'?'Prepare reference with AI':'Подготовить эталон с ИИ')+'</button><button type="button" data-validate-tests="'+k+'">'+(lang==='en'?'Check reference against tests':'Проверить эталон и тесты')+'</button><output data-test-status="'+k+'" role="status">'+esc(l.validationMessage||'')+'</output><button type="button" data-repair-tests="'+k+'">'+(lang==='en'?'Repair discrepancies with AI':'Исправить расхождения с ИИ')+'</button>'+(l.changes?'<details><summary>Что исправил ИИ</summary><p>'+esc(l.changes)+'</p></details>':'')+((l.validationDetails||[]).some(d=>!d.ok)?'<details><summary>Ошибки проверки эталона</summary>'+(l.validationDetails||[]).map((d,i)=>'<p>Тест '+(i+1)+' · '+(d.ok?'Пройден':'Ошибка')+'</p><pre>'+esc(d.explanation)+'\nОжидалось: '+esc(d.expected)+'\nПолучено: '+esc(d.actual)+'</pre>').join('')+'</details>':''):'')+'<label>'+(lang==='kk'?'Жауапты тексеру':lang==='en'?'Answer grading':'Проверка ответа')+'<select data-lms-gradingMode="'+k+'">'+[['auto',lang==='en'?'Auto':'Автоматически'],['ai',lang==='en'?'AI against criteria':'ИИ по критериям'],['exact',lang==='en'?'Exact short answer':'Точное совпадение короткого ответа']].map(([value,label])=>'<option value="'+value+'" '+((l.gradingMode||'auto')===value?'selected':'')+'>'+esc(label)+'</option>').join('')+'</select></label>'+field('videoLink','video',l.video)+'<label>'+txt('codeLanguage')+'<select data-lms-language="'+k+'">'+['Java','C++','Python'].map(v=>'<option '+(l.language===v?'selected':'')+'>'+v+'</option>').join('')+'</select></label><label>'+txt('kind')+'<select data-lms-kind="'+k+'"><option value="regular">'+txt('regular')+'</option><option value="exam" '+(l.finalExam?'selected':'')+'>'+txt('exam')+'</option><option value="project" '+(l.project?'selected':'')+'>'+txt('project')+'</option></select></label><label class="check"><input type="checkbox" data-lms-required="'+k+'" '+(l.required!==false?'checked':'')+'>'+txt('required')+'</label><details><summary>'+txt('testEditor')+'</summary><textarea data-lms-tests="'+k+'" rows="5">'+esc(JSON.stringify(l.tests||[],null,2))+'</textarea></details></div>');
 });return el.innerHTML;
};
readCourseDraft=function(){originalRead();const props=['referenceSolution','gradingMode','topic','objective','example','criteria','question','expected','video','language','kind','required','tests'];props.forEach(prop=>document.querySelectorAll('[data-lms-'+prop+']').forEach(input=>{const [si,li]=input.getAttribute('data-lms-'+prop).split('|').map(Number),l=courseDraftSections[si]&&courseDraftSections[si].lessons[li];if(!l)return;if(prop==='kind'){l.project=input.value==='project';l.finalExam=input.value==='exam';}else if(prop==='required')l.required=input.checked;else if(prop==='tests'){let tests;try{tests=JSON.parse(input.value||'[]');}catch(e){throw Error(tr('invalidTests'));}if(!Array.isArray(tests)||tests.some(x=>!x||typeof x.input!=='string'||typeof x.expected!=='string'))throw Error(tr('invalidTests'));l.tests=tests;}else l[prop]=input.value;}));courseDraftSections.forEach(section=>section.lessons.forEach(lesson=>{if((lesson.tests||[]).length){lesson.validationRequired=true;if(lesson.testValidation&&lesson.validationFingerprint&&lesson.validationFingerprint!==validationFingerprint(lesson)){lesson.testValidation='';lesson.validationMessage='Задание изменено. Повторите проверку эталона.';}}}));};
renderLearningCourses=function(){
 previous();
 const root=$('#content'),builder=root.querySelector('.course-create-panel'),teacher=state.user.role==='teacher';
 if(owner!==state.user.id){owner=state.user.id;selected='';area='mine';tab='overview';lessonId='';drafts.clear();results.clear();viewedRequests.clear();}
 const allCourses=state.courses||[],courses=allCourses.filter(c=>!c.deleted),certs=state.courseCertificates||[],personal=state.courseProgress||[],roster=state.courseStudentProgress||[];
 const members=c=>roster.filter(r=>r.course===c.id);
 const own=c=>personal.filter(p=>p.course===c.id);
 function learning(c){if(!teacher&&c.learningSummary)return c.learningSummary;const rows=teacher?members(c).map(r=>r.learningSummary).filter(Boolean):[];return {masteryPercent:rows.filter(r=>r.masteryPercent!=null).length?Math.round(rows.filter(r=>r.masteryPercent!=null).reduce((n,r)=>n+r.masteryPercent,0)/rows.filter(r=>r.masteryPercent!=null).length):null,viewedPercent:rows.length?Math.round(rows.reduce((n,r)=>n+(r.viewedPercent||0),0)/rows.length):null,requiredAssessments:lessons(c).filter(mandatory).length,verifiedAssessments:rows.reduce((n,r)=>n+r.verifiedAssessments,0),attempts:rows.reduce((n,r)=>n+r.attempts,0)};}
 const pct=c=>learning(c).masteryPercent;
 const completed=courses.filter(c=>pct(c)===100),measured=courses.filter(c=>pct(c)!=null);
 root.innerHTML='<section class="lms-workspace"><header class="lms-heading"><div><span class="lms-eyebrow">ZERDEAI LEARNING</span><h1>'+txt('title')+'</h1><p>'+txt('subtitle')+'</p></div>'+(teacher?'<button class="primary" data-lms-create>'+navGlyph('create')+txt('create')+'</button>':'')+'</header><nav class="lms-nav" aria-label="'+txt('title')+'">'+['mine','catalog','recommended','done','certs'].concat(teacher?['builder','trash']:[]).map(k=>'<button data-lms-area="'+k+'" class="'+(area===k?'selected':'')+'">'+(k==='trash'?(lang==='kk'?'Курстар себеті':lang==='en'?'Deleted courses':'Корзина курсов'):txt(k))+(k==='mine'?' <b>'+courses.length+'</b>':k==='done'?' <b>'+completed.length+'</b>':'')+'</button>').join('')+'</nav><div class="lms-kpis">'+[['total',courses.length,'courses'],[teacher?'people':'lessonCount',teacher?new Set(roster.map(r=>r.studentId)).size:courses.reduce((n,c)=>n+lessons(c).length,0),'students'],['verified',measured.length?fmt(Math.round(measured.reduce((n,c)=>n+pct(c),0)/measured.length)):'—','progress'],['issued',certs.filter(c=>c.schemaVersion===2).length,'archive']].map(([label,val,ico])=>'<article><span class="lms-kpi-icon">'+navGlyph(ico)+'</span><div><small>'+txt(label)+'</small><strong>'+esc(val)+'</strong></div></article>').join('')+'</div><div id="lmsBuilder"></div><div class="lms-toolbar"><input id="lmsSearch" type="search" placeholder="'+txt('search')+'" aria-label="'+txt('search')+'"><select id="lmsKind" aria-label="'+txt('all')+'">'+[['','all'],['mixed','mixed'],['text','text'],['video','video']].map(([v,k])=>'<option value="'+v+'">'+txt(k)+'</option>').join('')+'</select><select id="lmsSort" aria-label="'+txt('byName')+'"><option value="new">'+txt('newest')+'</option><option value="progress">'+txt('byProgress')+'</option><option value="name">'+txt('byName')+'</option></select></div><div id="lmsLayout"></div></section>';
 if(builder){$('#lmsBuilder').appendChild(builder);builder.hidden=area!=='builder';setupBuilder();}
 /* Пояснение RU: Создаёт редактор структуры курса и обработчики его действий. */
 function setupBuilder(){
  const form=builder.querySelector('form'),generate=form.querySelector('#courseGenerate');
  const baseBind=window.bindCourseBuilder;
  window.bindCourseBuilder=function(){
   baseBind();
   document.querySelectorAll('[data-repair-tests]').forEach(button=>button.onclick=()=>run(async()=>{
    readCourseDraft();const [si,li]=button.dataset.repairTests.split('|').map(Number),lesson=courseDraftSections[si].lessons[li],signature=JSON.stringify(lesson),copy=JSON.parse(signature),status=button.previousElementSibling;
    if(!confirm('ИИ может исправить эталон, ожидаемый вывод и уточнить условие. Применить исправление к черновику?'))return;
    button.disabled=true;
    try{const result=await verifyPractice(copy,message=>status.textContent=message);if(!button.isConnected)return;readCourseDraft();if(signature!==JSON.stringify(lesson))throw Error('Урок изменился во время исправления. Повторите действие.');
      Object.assign(lesson,copy);$('#coursePublished').checked=false;$('#courseStructure').innerHTML=courseBuilderSections();window.bindCourseBuilder();toast(result.valid?'Эталон исправлен и прошёл тесты. Проверьте изменения и сохраните курс.':'Автоисправление не завершено. Подробности показаны внутри урока.',!result.valid);
    }catch(e){status.textContent=e.message;}finally{button.disabled=false;}
   }));

   document.querySelectorAll('[data-generate-reference]').forEach(button=>button.onclick=()=>run(async()=>{
    readCourseDraft();const [si,li]=button.dataset.generateReference.split('|').map(Number),lesson=courseDraftSections[si].lessons[li];if(lesson.referenceSolution&&!confirm('Заменить эталонное решение в редакторе?'))return;
    const output=button.nextElementSibling.nextElementSibling;const signature=JSON.stringify([lesson.question,lesson.language,lesson.tests]);button.disabled=true;output.textContent='Готовлю эталон…';
    try{const result=await api('course/reference',{lesson});if(!button.isConnected)return;readCourseDraft();if(signature!==JSON.stringify([lesson.question,lesson.language,lesson.tests]))throw Error('Задание изменилось. Повторите запрос.');
      lesson.referenceSolution=result.referenceSolution;lesson.testValidation='';lesson.validationRequired=true;lesson.validationMessage=result.explanation+' Проверьте эталон и тесты перед публикацией.';$('#coursePublished').checked=false;$('#courseStructure').innerHTML=courseBuilderSections();window.bindCourseBuilder();
    }catch(e){output.textContent=e.message;}finally{button.disabled=false;}
   }));

   document.querySelectorAll('[data-validate-tests]').forEach(button=>button.onclick=()=>run(async()=>{
      readCourseDraft();const [si,li]=button.dataset.validateTests.split('|').map(Number),lesson=courseDraftSections[si].lessons[li];const output=button.nextElementSibling;
      const signature=JSON.stringify([lesson.question,lesson.language,lesson.tests,lesson.referenceSolution]);button.disabled=true;output.textContent='Проверяю эталон в Docker…';
      try{const result=await api('course/validate-tests',{lesson});if(!button.isConnected)return;readCourseDraft();
        if(signature!==JSON.stringify([lesson.question,lesson.language,lesson.tests,lesson.referenceSolution]))throw Error('Задание изменилось. Повторите проверку.');
        lesson.validationRequired=true;lesson.testValidation=result.valid?result.token:'';if(result.valid)lesson.validationFingerprint=validationFingerprint(lesson);
        lesson.validationMessage=result.passed+'/'+result.total+' · '+(result.valid?'Эталон прошёл все тесты':'Есть расхождения. Проверьте условие, тесты и эталон.');
        output.innerHTML='<p>'+esc(lesson.validationMessage)+'</p>'+result.details.map((d,i)=>'<details><summary>Тест '+(i+1)+' · '+(d.ok?'Пройден':'Расхождение')+'</summary><p>Ожидалось</p><pre>'+esc(d.expected)+'</pre><p>Получено</p><pre>'+esc(d.actual)+'</pre><p>'+esc(d.explanation)+'</p></details>').join('');
      }catch(e){output.textContent=e.message;}finally{button.disabled=false;}
   }));

   document.querySelectorAll('[data-fill-lesson]').forEach(button=>button.onclick=()=>run(async()=>{
    readCourseDraft();const [si,li]=button.dataset.fillLesson.split('|').map(Number),section=courseDraftSections[si],lesson=section.lessons[li];
    const status=button.nextElementSibling;button.disabled=true;status.textContent=lang==='kk'?'Дайындалуда…':lang==='en'?'Preparing…':'Заполняю урок…';
    try{
      const outline=courseDraftSections.map(s=>s.title+': '+s.lessons.map(l=>l.title).join(', ')).join('\n');
      const result=await api('course/develop',{title:$('#courseTitle').value,module:section.title,lesson:lesson.title,existing:{content:lesson.content||'',question:lesson.question||'',topic:lesson.topic||''},outline,language:$('#lmsLanguage').value,materialIds:Array.from($('#courseMaterials').selectedOptions).map(o=>o.value)});
      if(!button.isConnected)return;
      for(const key of ['topic','content','objective','example','criteria'])if(!String(lesson[key]||'').trim())lesson[key]=result[key];
      if(!String(lesson.question||'').trim()){lesson.question=result.question;lesson.expected=result.expected;}
      else if(!String(lesson.expected||'').trim())toast('У существующего вопроса нет ответа. Укажите проверенный ответ перед публикацией.');
      lesson.generated=true;lesson.reviewRequired=true;$('#coursePublished').checked=false;
      $('#courseStructure').innerHTML=courseBuilderSections();window.bindCourseBuilder();toast(tr('review'));
    }catch(error){status.textContent=error.message;button.disabled=false;}
   }));

   document.querySelectorAll('#courseAddSection,[data-course-add-lesson],[data-course-remove-lesson],[data-course-remove-section]').forEach(button=>{
    const action=button.onclick;if(!action)return;
    button.onclick=function(event){try{action.call(this,event);window.bindCourseBuilder();}catch(error){toast(error.message,true);}};
   });
  };
  window.bindCourseBuilder();
  const tools=document.createElement('section');tools.className='lms-builder-notice';tools.innerHTML='<p>'+txt('review')+'</p><small>'+txt('versionNote')+'</small><label>'+txt('lessonLanguage')+'<select id="lmsLanguage"><option value="ru">Русский</option><option value="kk">Қазақша</option><option value="en">English</option></select></label><div class="lms-actions"><button type="button" id="lmsDevelop">'+txt('develop')+'</button><button type="button" id="lmsJava">'+txt('starter')+' Java (RU)</button><button type="button" id="lmsCpp">'+txt('starter')+' C++ (RU)</button></div>';
  generate.parentNode.after(tools);
  const count=document.createElement('div');count.className='lms-actions';count.innerHTML='<label>'+(lang==='kk'?'Модульдер саны':lang==='en'?'Number of modules':'Количество модулей')+'<input id="lmsModuleCount" type="number" min="1" max="20" step="1" value="5"></label><button id="lmsOutline" type="button">'+(lang==='kk'?'Жоспар қосу':lang==='en'?'Add module outline':'Добавить план модулей')+'</button>';tools.prepend(count);
  /* Пояснение RU: Читает и проверяет запрошенное число модулей в редакторе. */
  function moduleCount(){const n=Number($('#lmsModuleCount').value);if(!Number.isInteger(n)||n<1||n>20)throw Error('Количество модулей — целое число от 1 до 20');return n;}
  $('#lmsOutline').onclick=()=>run(async()=>{readCourseDraft();const n=moduleCount();if(courseDraftSections.length+n>100)throw Error('Максимум 100 модулей');for(let i=0;i<n;i++)courseDraftSections.push({title:(lang==='en'?'Module ':lang==='kk'?'Модуль ':'Модуль ')+(courseDraftSections.length+1),lessons:[{title:lang==='en'?'Lesson 1':lang==='kk'?'Сабақ 1':'Урок 1',content:''}]});$('#courseStructure').innerHTML=courseBuilderSections();window.bindCourseBuilder();});

  const hint=document.createElement('p');hint.textContent=lang==='kk'?'ЖИ түймесі толық емес сабақтардың теориясын, мысалдарын және тексерулерін толтырады.':lang==='en'?'Develop lessons fills missing theory, examples and assessments. Review changes before saving.':'«Создать уроки и проверки по плану» заполняет неполные уроки, в том числе уроки с уже заданным вопросом. Проверьте результат перед сохранением.';tools.prepend(hint);$('#lmsLanguage').value=lang;
  const groupAll=document.createElement('button');groupAll.type='button';groupAll.textContent=lang==='kk'?'Барлық топтарды таңдау':lang==='en'?'Select all my groups':'Выбрать все мои группы';$('#courseGroups').after(groupAll);groupAll.onclick=()=>Array.from($('#courseGroups').options).forEach(o=>o.selected=true);
  const label=document.createElement('label');label.innerHTML=txt('assignStudents')+'<select multiple id="lmsStudents">'+(state.users||[]).filter(u=>u.role==='student'&&(state.groups||[]).some(g=>g.id===u.group)).map(u=>'<option value="'+esc(u.id)+'">'+esc(u.name)+'</option>').join('')+'</select>';form.querySelector('#courseGroups').parentNode.after(label);
  const certificateField=document.createElement('label');certificateField.innerHTML=(lang==='kk'?'Сертификат беру шарты':lang==='en'?'Certificate requirements':'Условия выдачи сертификата')+'<select id="lmsCertificatePolicy"><option value="all-required">'+(lang==='en'?'All required course assessments':'Все обязательные задания курса')+'</option><option value="exam-project">'+(lang==='en'?'Required assessments, final exam and project':'Обязательные задания, итоговый экзамен и проект')+'</option></select>';form.querySelector('#courseType').parentNode.after(certificateField);
  const practiceTools=document.createElement('div');practiceTools.className='lms-actions';
  practiceTools.innerHTML='<label class="check"><input type="checkbox" id="lmsWithPractice" checked>'+(lang==='kk'?'Курс жасағанда бағдарламалау практикасын қосу':lang==='en'?'Include programming practice when generating a course':'Добавлять практику программирования при генерации курса')+'</label><label>'+(lang==='kk'?'Практика тілі':lang==='en'?'Practice language':'Язык практики')+'<select id="lmsPracticeLanguage"><option>Java</option><option>Python</option><option>C++</option></select></label><button id="lmsAddPractice" type="button">'+(lang==='kk'?'Модульдерге практика қосу':lang==='en'?'Add practice to modules':'Добавить или проверить практику модулей')+'</button><output id="lmsPracticeStatus" role="status"></output>';tools.append(practiceTools);
  let practiceBusy=false;
  /* Пояснение RU: Добавляет практику в структуру модулей, сохраняя существующие уроки. */
  async function addPractice(){
    if(practiceBusy)throw Error('Генерация практики уже выполняется');
    readCourseDraft();
    const todo=courseDraftSections.flatMap(section=>{const practical=(section.lessons||[]).filter(l=>l.question&&(l.tests||[]).length);return practical.length?practical.filter(exercise=>!exercise.testValidation).map(exercise=>({section,exercise})):[{section,exercise:null}];});
    if(!courseDraftSections.length)throw Error(tr('planFirst'));if(!todo.length){toast(lang==='en'?'All practice tasks have verified references.':'Во всех модулях практика уже проверена.');return;}
    if(!$('#courseTitle').value.trim())throw Error('Введите название курса');
    practiceBusy=true;const b=$('#lmsAddPractice'),status=$('#lmsPracticeStatus');b.disabled=true;const invalid=[];
    const codeLanguage=$('#lmsPracticeLanguage').value;const controlStates=new Map();function freeze(){form.querySelectorAll('input,button,select,textarea').forEach(el=>{if(!controlStates.has(el))controlStates.set(el,el.disabled);el.disabled=true;});}freeze();
    const outline=courseDraftSections.map(s=>s.title+': '+s.lessons.map(l=>l.title).join(', ')).join('\n');
    try{for(let i=0;i<todo.length;i++){
      const {section,exercise}=todo[i];status.textContent=(i+1)+' / '+todo.length+' · '+section.title;
      const result=exercise||await api('course/develop',{title:$('#courseTitle').value,module:section.title,lesson:section.title,practice:true,codeLanguage,moduleTheory:section.lessons.map(l=>l.content||'').join('\n').slice(0,16000),outline,language:$('#lmsLanguage').value,materialIds:Array.from($('#courseMaterials').selectedOptions).map(o=>o.value)});
      if(!b.isConnected)return;
      if(!result.question||!Array.isArray(result.tests)||result.tests.length<3)throw Error('ИИ не вернул практическое задание с автотестами');
      if(!exercise)section.lessons.push(result);$('#coursePublished').checked=false;
      $('#courseStructure').innerHTML=courseBuilderSections();window.bindCourseBuilder();freeze();
      const validation=await verifyPractice(result,message=>status.textContent=message);if(!b.isConnected)return;
      result.testValidation=validation.valid?validation.token:'';
      result.validationMessage=validation.passed+'/'+validation.total+' · '+(validation.valid?'Эталон проверен':'Исправьте расхождения эталона и тестов');
      $('#courseStructure').innerHTML=courseBuilderSections();window.bindCourseBuilder();freeze();
      if(!validation.valid){invalid.push(section.title+' — '+result.title);status.textContent='У модуля «'+section.title+'» остались расхождения. Диагностика сохранена в уроке. Генерация продолжается.';}
    }const failed=courseDraftSections.flatMap(s=>s.lessons).filter(l=>(l.tests||[]).length&&l.validationRequired&&!l.testValidation);status.textContent=failed.length?'Требуют проверки ('+failed.length+'): '+failed.map(l=>l.title).join(', ')+'. Подробности находятся в уроках.':'Практика создана и эталоны прошли тесты. Проверьте задания и сохраните курс.';
    }catch(e){status.textContent=e.message+' '+(lang==='en'?'Completed tasks are kept in the editor.':'Готовые задания остались в редакторе. Повторное нажатие продолжит оставшиеся модули.');throw e;}finally{practiceBusy=false;for(const [el,disabled]of controlStates)el.disabled=disabled;b.disabled=false;}
  }
  $('#lmsAddPractice').onclick=()=>run(addPractice);
  /* Пояснение RU: Запрашивает заполнение учебного содержания по плану и обновляет черновик. */
  async function developGeneratedLessons(){
    const todo=courseDraftSections.flatMap(section=>section.lessons.map(lesson=>({section,lesson})));
    const outline=courseDraftSections.map(s=>s.title+': '+s.lessons.map(l=>l.title).join(', ')).join('\n');
    const status=$('#lmsPracticeStatus');
    for(let i=0;i<todo.length;i++){
      const {section,lesson}=todo[i];status.textContent='Урок '+(i+1)+' / '+todo.length+' · '+lesson.title;
      const result=await api('course/develop',{title:$('#courseTitle').value,module:section.title,lesson:lesson.title,outline,language:$('#lmsLanguage').value,materialIds:Array.from($('#courseMaterials').selectedOptions).map(o=>o.value)});
      if(!generate.isConnected)return false;
      Object.assign(lesson,result);$('#courseStructure').innerHTML=courseBuilderSections();window.bindCourseBuilder();
    }
    return true;
  }
  generate.onclick=()=>{run(async()=>{readCourseDraft();if(practiceBusy)throw Error('Дождитесь генерации практики');generate.disabled=true;try{const g=await api('course/generate',{moduleCount:moduleCount(),title:$('#courseTitle').value,description:$('#courseDescription').value,kind:$('#courseType').value,language:$('#lmsLanguage').value,materialIds:Array.from($('#courseMaterials').selectedOptions).map(o=>o.value)});courseDraftSections=g.sections||[];$('#courseDescription').value=g.description||$('#courseDescription').value;$('#coursePublished').checked=false;$('#courseStructure').innerHTML=courseBuilderSections();window.bindCourseBuilder();if(!await developGeneratedLessons())return;if($('#lmsWithPractice').checked)await addPractice();toast(tr('review'));}finally{generate.disabled=false;}});};
  $('#lmsDevelop').onclick=()=>run(async()=>{readCourseDraft();if(!courseDraftSections.length)throw Error(tr('planFirst'));const todo=courseDraftSections.flatMap(s=>(s.lessons||[]).filter(l=>!l.question||!l.content||!l.objective||!l.example||!l.criteria).map(l=>({s,l})));if(!todo.length){toast(tr('allChecks'));return;}const b=$('#lmsDevelop');b.disabled=true;try{const outline=courseDraftSections.map(s=>s.title+': '+s.lessons.map(l=>l.title).join(', ')).join('\n');for(const item of todo){b.textContent=tr('developing')+': '+item.l.title;const r=await api('course/develop',{title:$('#courseTitle').value,module:item.s.title,lesson:item.l.title,outline,language:$('#lmsLanguage').value,materialIds:Array.from($('#courseMaterials').selectedOptions).map(o=>o.value)});if(!b.isConnected)return;Object.assign(item.l,r);$('#courseStructure').innerHTML=courseBuilderSections();window.bindCourseBuilder();}$('#coursePublished').checked=false;toast(tr('review'));}finally{b.disabled=false;b.textContent=tr('develop');}});
  for(const [selector,factory,language]of[['lmsJava',javaModules,'Java'],['lmsCpp',cppModules,'C++']])$('#'+selector).onclick=()=>{if(courseDraftSections.length&&!confirm(lang==='kk'?'Редактордағы жоспарды үлгімен ауыстыру керек пе?':lang==='en'?'Replace the current editor outline with the template?':'Заменить текущий план в редакторе полным шаблоном? Сохранение курса выполняется отдельно.'))return;courseDraftSections=fullTemplate(factory,language);$('#courseTitle').value=language+' · '+tr('starter');$('#courseDescription').value=tr('review');$('#courseType').value='mixed';$('#coursePublished').checked=false;$('#courseStructure').innerHTML=courseBuilderSections();window.bindCourseBuilder();};
  form.onsubmit=e=>{e.preventDefault();run(async()=>{if(practiceBusy)throw Error('Дождитесь генерации практики перед сохранением');readCourseDraft();if($('#coursePublished').checked){const missing=courseDraftSections.flatMap(s=>s.lessons).filter(l=>(l.tests||[]).length&&!l.testValidation);if(missing.length)throw Error('Не проверены задания: '+missing.map(l=>l.title).join(', ')+'. Нажмите «Добавить или проверить практику модулей».');}const existing=courses.find(c=>c.id===form.dataset.courseId);await api('course/save',{id:form.dataset.courseId||'',version:existing?existing.version||0:0,certificatePolicy:$('#lmsCertificatePolicy').value,title:$('#courseTitle').value,description:$('#courseDescription').value,kind:$('#courseType').value,groups:Array.from($('#courseGroups').selectedOptions).map(o=>o.value),students:Array.from($('#lmsStudents').selectedOptions).map(o=>o.value),materialIds:Array.from($('#courseMaterials').selectedOptions).map(o=>o.value),sections:courseDraftSections,published:$('#coursePublished').checked});courseDraftSections=[];await reload();renderLearningCourses();toast(tr('saved'));});};
 }
 function edit(id){if(!builder)return;builder.hidden=false;if(id){actions.editCourse(id);const c=courses.find(c=>c.id===id);$('#lmsCertificatePolicy').value=c.certificatePolicy||'exam-project';Array.from($('#lmsStudents').options).forEach(o=>o.selected=(c.students||[]).includes(o.value));window.bindCourseBuilder();}else{builder.open=false;builder.querySelector('summary').click();Array.from($('#lmsStudents').options).forEach(o=>o.selected=false);$('#lmsCertificatePolicy').value='all-required';}builder.scrollIntoView({behavior:'smooth',block:'start'});}
 function draw(){
  const layout=$('#lmsLayout');
  if(area==='certs'){layout.innerHTML='<div class="lms-certificates">'+(certs.map(c=>'<article class="lms-box lms-certificate"><span class="lms-eyebrow">'+(c.legacyEdition?'LEGACY EDITION · '+c.legacyNumber+' / '+c.legacyTotal:'ZERDEAI')+'</span><h2>'+esc(c.title)+'</h2><p>'+esc(c.name)+'</p><small>'+esc(dateLabel(c.date))+'</small>'+((c.schemaVersion===2||c.legacyEdition)?'<p>'+txt('verified')+' · '+c.grade+'/100</p><button class="primary" data-lms-cert="'+esc(c.id)+'">'+txt('download')+'</button>':'<p>'+txt('archiveNotice')+'</p><button data-lms-archive="'+esc(c.id)+'">'+txt('archive')+'</button>')+'</article>').join('')||'<div class="lms-empty">'+txt('noCerts')+'</div>')+'</div>';return;}
  const q=$('#lmsSearch').value.trim().toLowerCase(),kind=$('#lmsKind').value;
  let list=(area==='trash'?allCourses.filter(c=>c.deleted):courses).filter(c=>(area!=='done'||completed.includes(c))&&(area!=='mine'||teacher||c.published)&&(area!=='recommended'||c.published&&pct(c)!==100)&&(!kind||kind===c.kind)&&(c.title+' '+c.description).toLowerCase().includes(q));
  list.sort((a,b)=>$('#lmsSort').value==='name'?a.title.localeCompare(b.title):$('#lmsSort').value==='progress'?(pct(b)||0)-(pct(a)||0):(b.updated||0)-(a.updated||0));
  if(area==='recommended')list.sort((a,b)=>(learning(b).attempts||0)-(learning(a).attempts||0));
  const c=list.find(c=>c.id===selected)||list[0];if(!c){layout.innerHTML='<div class="lms-empty">'+txt('noCourses')+'</div>';return;}selected=c.id;
  const ls=lessons(c),sections=c.sections||[],rows=members(c),p=own(c),summary=learning(c);
  const progress=l=>p.find(x=>x.lesson===l.id),passed=l=>!!(progress(l)&&progress(l).verified===l.revision),read=l=>!!(progress(l)&&(progress(l).viewed||progress(l).completed||(progress(l).history||[]).length));
  const eligible=ls.filter(l=>tab==='practice'?isCode(l)&&!l.project&&!l.finalExam:tab==='tests'?assessed(l)&&!isCode(l)&&!l.project:tab==='project'?l.project:true);
  const active=eligible.find(l=>l.id===lessonId)||eligible.find(l=>assessed(l)?!passed(l):!read(l))||eligible[0];
  const prerequisites=active?ls.slice(0,ls.indexOf(active)).filter(mandatory):[],locked=!teacher&&prerequisites.some(l=>!passed(l));
  function studentLinks(){return teacher?(rows.map(r=>'<button class="lms-student" data-lms-person="'+esc(r.studentId)+'"><span>'+esc(r.student)+'</span><span>'+txt('verified')+' '+fmt(r.learningSummary&&r.learningSummary.masteryPercent)+'</span></button>').join('')||'<p>'+txt('noStudents')+'</p>'):'<button data-lms-person="'+esc(state.user.id)+'">'+txt('myAnalysis')+'</button>';}
  const about='<article class="lms-box"><h3>'+txt('about')+'</h3><p class="lms-prose">'+esc(c.description)+'</p><h3>'+txt('outcomes')+'</h3><ol class="lms-outcomes">'+sections.map(s=>'<li>'+esc(s.title)+'</li>').join('')+'</ol></article>';
  const earned=!teacher&&certs.find(cert=>cert.course===c.id&&(cert.schemaVersion===2||cert.legacyEdition)&&cert.courseRevision===summary.courseRevision);
  const meters='<article class="lms-box lms-progress"><h3>'+txt('verified')+'</h3><strong>'+fmt(summary.masteryPercent)+'</strong>'+bar(summary.masteryPercent)+'<p>'+txt('viewed')+' <b>'+fmt(summary.viewedPercent)+'</b></p>'+bar(summary.viewedPercent,tr('viewed'))+'<small>'+txt('readExplanation')+'</small><hr><p>'+txt('attempts')+' <b>'+summary.attempts+'</b></p><p>'+(c.certificatePolicy==='all-required'?(lang==='kk'?'Сертификат барлық міндетті тапсырмалар орындалғаннан кейін беріледі.':lang==='en'?'A certificate is issued after all required assessments are passed.':'Сертификат выдаётся после выполнения всех обязательных заданий курса.'):txt(c.certificateEligible?'certRule':'noCertRule'))+'</p>'+(teacher?(c.certificatePolicy!=='all-required'?'<button data-course-manage="certifyRequired">'+(lang==='en'?'Enable completion certificate':'Выдавать сертификат за все обязательные задания')+'</button>':'')+'<button data-lms-tab="students">'+txt('students')+' · '+rows.length+'</button>':studentLinks())+'</article>';
  function moduleStats(){return '<p>'+txt('evidenceOnly')+'</p><div class="lms-table-scroll"><table><thead><tr><th>'+txt('module')+'</th><th>'+txt('passedCount')+'</th><th>'+txt('attempts')+'</th><th>'+txt('errors')+'</th></tr></thead><tbody>'+sections.map(s=>{const ids=new Set(s.lessons.filter(mandatory).map(l=>l.id)),evidence=teacher?rows.flatMap(r=>r.outcomes||[]):p.map(r=>({lesson:r.lesson,passed:ls.some(l=>l.id===r.lesson&&l.revision===r.verified),history:(r.history||[]).filter(h=>ls.some(l=>l.id===r.lesson&&l.revision===h.revision))})),filtered=evidence.filter(r=>ids.has(r.lesson)),h=filtered.flatMap(r=>r.history||[]);return '<tr><td>'+esc(s.title)+'</td><td>'+filtered.filter(r=>r.passed).length+'/'+(ids.size*(teacher?rows.length:1))+'</td><td>'+h.length+'</td><td>'+h.filter(a=>a.grade<100).length+'</td></tr>';}).join('')+'</tbody></table></div>';}
  let body=about+meters;
  if(tab==='students'||tab==='analytics')body='<article class="lms-box lms-wide"><h3>'+txt(tab)+'</h3>'+(tab==='analytics'?moduleStats():'')+(earned?'<button class="primary" data-lms-cert="'+esc(earned.id)+'">'+(lang==='kk'?'Сертификатты жүктеу':lang==='en'?'Download certificate':'Скачать сертификат')+'</button>':'')+studentLinks()+'</article>';
  else if(tab!=='overview'){
   body='<aside class="lms-box lms-syllabus"><h3>'+txt('lessons')+'</h3>'+sections.filter(s=>s.lessons.some(l=>eligible.includes(l))).map(s=>'<h4>'+esc(s.title)+'</h4>'+s.lessons.filter(l=>eligible.includes(l)).map(l=>'<button data-lms-lesson="'+esc(l.id)+'" class="'+(active===l?'selected':'')+'"><span class="lms-lesson-state">'+(passed(l)?'✓':read(l)?'◉':'○')+'</span><span>'+esc(l.title)+(l.finalExam?'<small>'+txt('exam')+'</small>':l.project?'<small>'+txt('project')+'</small>':'')+'</span></button>').join('')).join('')+'</aside><article class="lms-box lms-reader">';
   if(!active)body+='<h3>'+txt(tab)+'</h3><p>'+txt('noType')+'</p><p>'+esc(lang==='kk'?'Бұл курсқа осы түрдегі тексерулер әлі қосылмаған.':lang==='en'?'This course does not yet contain assessments of this type.':'В этот курс ещё не добавлены задания выбранного типа.')+'</p><button '+(teacher?'data-lms-edit':'data-lms-tab="lessons"')+'>'+txt(teacher?'edit':'lessons')+'</button>';
   else{
    const key=state.user.id+'|'+c.id+'|'+active.id+'|'+(active.revision||c.version),d=drafts.get(key)||{answer:isCode(active)&&typeof compilerStarter==='function'?compilerStarter(active.language||'Java'):'',input:'',clientId:''};
    drafts.set(key,d);
    body+='<div class="lms-lesson-heading"><span class="lms-badge">'+txt(active.finalExam?'exam':active.project?'project':assessed(active)?mandatory(active)?'required':'optional':'theory')+'</span><h2>'+esc(active.title)+'</h2></div>'+(active.objective?'<section class="lms-objective"><h4>'+txt('objective')+'</h4><p>'+esc(active.objective)+'</p></section>':'')+'<div class="lms-prose">'+esc(active.content)+'</div>'+(active.example?'<section><h4>'+txt('example')+'</h4><pre class="lms-example">'+esc(active.example)+'</pre></section>':'')+lessonVideo(active.video)+(active.criteria?'<section><h4>'+txt('criteria')+'</h4><p>'+esc(active.criteria)+'</p></section>':'');
    if(assessed(active)){
     body+='<section class="lms-exercise"><h3>'+txt('question')+'</h3><p class="lms-prose">'+esc(active.question)+'</p><small>'+esc(isCode(active)?(lang==='en'?'Your program is checked using automated tests.':'Программа проверяется запуском автотестов.'):active.gradingMode==='ai'?(lang==='en'?'Explain your reasoning. AI evaluates meaning against the lesson criteria.':'Объясните своими словами. ИИ оценивает смысл по критериям урока.'):(lang==='en'?'Enter a short exact answer.':'Введите короткий точный ответ.'))+'</small>'+(locked?'<p class="lms-warning">'+txt('locked')+'</p>':'');
     if(isCode(active))body+='<div class="lms-editor-toolbar"><span>'+esc(active.language||'Java')+' · '+txt('code')+'</span><span id="lmsLineCount"></span></div><div class="lms-editor"><pre aria-hidden="true" id="lmsHighlight"></pre><textarea spellcheck="false" autocapitalize="off" autocomplete="off" id="lmsAnswer" aria-label="'+txt('code')+'">'+esc(d.answer)+'</textarea></div><label>'+txt('input')+'<textarea rows="2" id="lmsInput">'+esc(d.input)+'</textarea></label><div class="lms-actions"><button data-lms-run '+(locked?'disabled':'')+'>'+txt('run')+'</button>';
     else body+='<label>'+txt('answer')+'<textarea id="lmsAnswer" rows="2" maxlength="2000">'+esc(d.answer)+'</textarea></label><div class="lms-actions">';
     if(!teacher)body+='<button class="primary" data-lms-submit '+(locked?'disabled':'')+'>'+txt('submit')+'</button>';body+='</div><div id="lmsResult" role="status" aria-live="polite"></div>';
     if(isCode(active))body+='<small>'+txt('sandbox')+'</small><h4>'+txt('console')+'</h4><pre id="lmsConsole" class="lms-console" aria-live="polite">'+txt('emptyConsole')+'</pre>';
     body+='</section>';
    }else if(!teacher)body+='<button data-lms-read '+(progress(active)&&progress(active).completed?'disabled':'')+'>'+txt(progress(active)&&progress(active).completed?'readDone':'read')+'</button>';
    body+='<details class="lms-tutor"><summary>'+txt('tutor')+'</summary><p>'+txt('hintHelp')+'</p><label>'+txt('tutorPrompt')+'<textarea id="lmsQuestion" rows="2" maxlength="1500"></textarea></label><button data-lms-ask>'+txt('hint')+'</button><div id="lmsHint" class="lms-prose" role="status"></div></details>';
    if(!teacher){const history=(progress(active)&&progress(active).history||[]).slice().reverse();body+='<details class="lms-history"><summary>'+txt('history')+' ('+history.length+')</summary>'+(history.map(h=>'<article><span>'+esc(dateLabel(h.date))+'</span><strong>'+h.grade+'/100</strong><small>'+txt(h.revision===active.revision?'currentVersion':'oldVersion')+'</small>'+(h.feedback||[]).map(f=>'<p>'+esc(f)+'</p>').join('')+'</article>').join('')||'<p>'+txt('noHistory')+'</p>')+'</details>';}
   }
   body+='</article>';
  }
  layout.innerHTML='<div class="lms-split"><aside class="lms-course-list">'+list.map(k=>'<button class="lms-course-card '+(k.id===c.id?'selected':'')+'" data-lms-course="'+esc(k.id)+'">'+cover(k)+'<span><small class="lms-badge">'+txt(k.published?'published':'draft')+'</small><strong>'+esc(k.title)+'</strong><small>'+k.sections.length+' '+txt('modules')+' · '+lessons(k).length+' '+txt('lessonCount')+'</small><span>'+txt('verified')+' <b>'+fmt(pct(k))+'</b></span>'+bar(pct(k))+'</span></button>').join('')+'</aside><section class="lms-detail"><header class="lms-course-hero">'+cover(c)+'<div><span class="lms-badge">'+txt(c.published?'published':'draft')+'</span><h2>'+esc(c.title)+'</h2><p>'+sections.length+' '+txt('modules')+' · '+ls.length+' '+txt('lessonCount')+'</p></div><button '+(teacher?'data-lms-edit':'data-lms-continue')+' class="primary">'+txt(teacher?'edit':'continue')+'</button>'+(teacher?'<div class="lms-actions">'+(c.deleted?'<button data-course-manage="restore">'+(lang==='kk'?'Қалпына келтіру':lang==='en'?'Restore':'Восстановить')+'</button>':'<button data-course-manage="assignAll">'+(lang==='kk'?'Барлық топтарға тағайындау':lang==='en'?'Assign to all my groups':'Назначить всем моим группам')+'</button><button data-course-manage="delete">'+(lang==='kk'?'Курсты жою':lang==='en'?'Delete course':'Удалить курс')+'</button>')+'</div>':'')+'</header><nav class="lms-subnav">'+['overview','lessons','practice','tests','project'].concat(teacher?['students','analytics']:['analytics']).map(k=>'<button data-lms-tab="'+k+'" class="'+(tab===k?'selected':'')+'">'+txt(k)+'</button>').join('')+'</nav><div class="lms-columns '+(tab!=='overview'&&tab!=='students'&&tab!=='analytics'?'is-lesson':'')+'">'+body+'</div>'+(tab==='overview'?(c.materials||[]).map(m=>'<button data-action="downloadCourseMaterial" data-id="'+esc(c.id+'|'+m.id)+'">'+esc(m.title)+' ↓</button>').join(''):'')+'</section></div>';
  bindLesson(c,active,p,locked);
 }
 /* Пояснение RU: Привязывает просмотр, запуск кода и официальную проверку ответа к текущему уроку. */
 function bindLesson(c,active,p,locked){
  const video=$('.lms-video video');if(video)video.addEventListener('error',()=>{const status=$('.lms-video-error');status.hidden=false;status.textContent=lang==='kk'?'Бейне файлы қолжетімсіз немесе пішімі қолдау таппайды.':lang==='en'?'Video file unavailable or unsupported. Use the link above.':'Видеофайл недоступен или его формат не поддерживается. Попробуйте ссылку выше.';});
  if(!active||!$('#lmsAnswer')&&!$('#lmsQuestion'))return;
  const key=state.user.id+'|'+c.id+'|'+active.id+'|'+(active.revision||c.version),draft=drafts.get(key)||{answer:'',input:'',clientId:''},answer=$('#lmsAnswer'),input=$('#lmsInput');drafts.set(key,draft);
  if(!teacher&&!p.some(r=>r.lesson===active.id&&(r.viewed||r.completed||(r.history||[]).length))&&!viewedRequests.has(key)){
   viewedRequests.add(key);const userId=state.user.id;
   api('course/progress',{course:c.id,lesson:active.id,viewed:true}).then(row=>{
    if(!state||state.user.id!==userId)return;
    state.courseProgress=(state.courseProgress||[]).filter(x=>x.id!==row.id).concat(row);
    const current=(state.courses||[]).find(x=>x.id===c.id);
    if(current&&current.learningSummary){const all=lessons(current),count=all.filter(l=>(state.courseProgress||[]).some(r=>r.course===c.id&&r.lesson===l.id&&(r.viewed||r.completed||(r.history||[]).length))).length;current.learningSummary.viewedLessons=count;current.learningSummary.viewedPercent=all.length?Math.round(count*1000/all.length)/10:null;}
   }).catch(error=>{viewedRequests.delete(key);if($('#lmsQuestion'))toast(error.message,true);});
  }
  function paintCode(){const pre=$('#lmsHighlight');if(!pre)return;pre.innerHTML=highlight(answer.value);pre.scrollTop=answer.scrollTop;pre.scrollLeft=answer.scrollLeft;$('#lmsLineCount').textContent=String(answer.value.split('\n').length);}
  if(answer){answer.oninput=()=>{draft.answer=answer.value;draft.clientId='';paintCode();};answer.onscroll=paintCode;answer.onkeydown=e=>{if(e.key==='Tab'&&!e.shiftKey&&isCode(active)){e.preventDefault();const start=answer.selectionStart,end=answer.selectionEnd;answer.setRangeText('  ',start,end,'end');answer.dispatchEvent(new Event('input'));}};paintCode();}
  if(input)input.oninput=()=>draft.input=input.value;
  const output=$('#lmsResult');function showResult(r){if(!output)return;output.innerHTML='<div class="lms-result '+(r.passed?'passed':'needs-work')+'"><strong>'+r.grade+'/100 · '+txt(r.passed?'passed':'retry')+'</strong>'+(r.feedback||[]).map(f=>'<p>'+esc(f)+'</p>').join('')+(r.checks||[]).map(v=>'<p>'+txt('checkLabel')+' '+v.number+' · '+txt(v.passed?'passed':'retry')+'</p>').join('')+'</div>';}
  if(results.has(key))showResult(results.get(key));
  const submit=$('[data-lms-submit]');if(submit)submit.onclick=()=>run(async()=>{submit.disabled=true;submit.textContent=tr('checking');if(!draft.clientId)draft.clientId='lesson-'+Date.now()+'-'+Math.random().toString(36).slice(2);try{const r=await api('course/check',{course:c.id,lesson:active.id,answer:answer.value,clientId:draft.clientId,language:lang});results.set(key,r);await reload();if(!submit.isConnected)return;lessonId=active.id;renderLearningCourses();}finally{if(submit.isConnected){submit.disabled=locked;submit.textContent=tr('submit');}}});
  if(answer&&isCode(active)){
    const review=document.createElement('button');review.type='button';review.textContent=lang==='en'?'Ask AI to review code':'Разобрать код с ИИ';const feedback=document.createElement('p');feedback.className='lms-prose';answer.closest('.lms-exercise').append(review,feedback);
    review.onclick=()=>run(async()=>{review.disabled=true;feedback.textContent='Анализирую код…';try{const result=await api('course/code-review',{course:c.id,lesson:active.id,code:answer.value,language:lang});if(review.isConnected)feedback.textContent=result.response;}catch(e){feedback.textContent=e.message;}finally{review.disabled=false;}});
  }
  const runner=$('[data-lms-run]');if(runner)runner.onclick=()=>run(async()=>{runner.disabled=true;runner.textContent=tr('running');const out=$('#lmsConsole');try{const r=await api('course/run',{course:c.id,lesson:active.id,code:answer.value,input:input.value});out.textContent=[r.output,r.error,r.timedOut?tr('timeout'):r.exitCode?tr('runError')+' '+r.exitCode:''].filter(Boolean).join('\n')||tr('noOutput');}catch(e){out.textContent=e.message;throw e;}finally{runner.disabled=locked;runner.textContent=tr('run');}});
  const readButton=$('[data-lms-read]');if(readButton)readButton.onclick=()=>run(async()=>{await api('course/progress',{course:c.id,lesson:active.id,completed:true});await reload();renderLearningCourses();});
  const ask=$('[data-lms-ask]');if(ask)ask.onclick=()=>run(async()=>{ask.disabled=true;try{const question=$('#lmsQuestion').value.trim();if(!question)throw Error(tr('tutorPrompt'));const r=await api('course/explain',{course:c.id,lesson:active.id,question,language:lang});if(ask.isConnected)$('#lmsHint').textContent=r.response;}finally{ask.disabled=false;}});
 }
 root.querySelector('.lms-workspace').onclick=e=>{
  const b=e.target.closest('button');if(!b||b.disabled)return;const d=b.dataset;
  if(d.lmsArea){area=d.lmsArea;tab='overview';renderLearningCourses();if(area==='builder'){const trigger=document.querySelector('.lms-workspace [data-lms-create]');if(trigger)trigger.click();}return;}
  if(d.courseManage){const c=allCourses.find(c=>c.id===selected);if(!c)return;
   if(d.courseManage==='certifyRequired'&&!confirm('Выдавать сертификат за выполнение всех обязательных заданий курса? Студенты с подтверждённым прохождением получат его при обновлении страницы.'))return;
   if(d.courseManage==='delete'&&!confirm(lang==='kk'?'Курсты себетке жылжыту керек пе?':lang==='en'?'Move this course to the trash?':'Переместить курс в корзину? Его можно будет восстановить.'))return;
   run(async()=>{b.disabled=true;try{await api('course/manage',{id:c.id,version:c.version||0,action:d.courseManage});await reload();if(d.courseManage!=='assignAll')area='mine';selected='';renderLearningCourses();toast(lang==='kk'?'Сақталды':lang==='en'?'Saved':'Готово');}finally{b.disabled=false;}});return;
  }
  if('lmsCreate'in d){edit('');return;}if('lmsEdit'in d){edit(selected);return;}
  if(d.lmsCourse){selected=d.lmsCourse;tab='overview';lessonId='';draw();return;}
  if(d.lmsTab){tab=d.lmsTab;lessonId='';draw();return;}
  if('lmsContinue'in d){tab='lessons';lessonId='';draw();return;}
  if(d.lmsLesson){lessonId=d.lmsLesson;draw();return;}
  if(d.lmsPerson){openAnalytics(d.lmsPerson,'ИИ-анализ');return;}
  if(d.lmsCert){run(async()=>{b.disabled=true;try{const r=await api('course/certificate',{id:d.lmsCert,language:lang});download(r.filename,new Blob([Uint8Array.from(atob(r.data),c=>c.charCodeAt(0))],{type:'application/pdf'}));}finally{b.disabled=false;}});return;}
  if(d.lmsArchive){const c=certs.find(c=>c.id===d.lmsArchive);download('ZerdeAI-archive-'+c.id+'.txt',new Blob([tr('archive')+'\n'+tr('archiveNotice')+'\n'+c.name+'\n'+c.title+'\nID '+c.id],{type:'text/plain;charset=utf-8'}));}
 };
 $('#lmsSearch').oninput=draw;$('#lmsKind').onchange=draw;$('#lmsSort').onchange=draw;draw();
};
})();
