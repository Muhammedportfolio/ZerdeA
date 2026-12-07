/*
 * Учебное описание ZerdeAI (RU).
 * Регрессионные тесты. Проверки расчётов аналитики, журнала, отчётов, планов и связи с заданиями. Тестовый main запускается сценариями scripts/test.ps1 и scripts/test.py.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
import java.nio.file.*;
import java.util.*;
import java.io.*;
import java.util.zip.*;
import org.apache.pdfbox.Loader;

/** Integration checks against isolated H2; no network/provider calls or live databases. */
class AnalyticsTest extends Util {
   static int count;
   interface Operation {void run()throws Exception;}
   static void ok(boolean value,String name){if(!value)throw new AssertionError(name);System.out.println("PASS "+name);count++;}
   static void rejects(Operation operation,String name)throws Exception{try{operation.run();throw new AssertionError(name+" accepted unexpectedly");}catch(IllegalArgumentException expected){ok(true,name);}}
   static boolean number(Object value,double expected){return value instanceof Number n&&Math.abs(n.doubleValue()-expected)<0.00001;}
   static Map<String,Object> task(String group,String title){var task=SuiteTest.task();task.put("title",title);task.put("topic","Циклы");task.put("subject","Java");var settings=obj(task.get("settings"));settings.put("groups",List.of(group));settings.put("attempts",10);settings.put("shuffle",false);return task;}
   static Map<String,Object> submit(Service service,Map<String,Object> student,Map<String,Object> task,int a,int b)throws Exception{
      var attempt=service.start(student,m("id",task.get("id")));return service.submit(student,m("id",attempt.get("id"),"revision",attempt.get("revision"),"answers",List.of(a,b)));
   }
   static Map<String,Object> metrics(StudentAnalytics analytics,Map<String,Object> viewer,Map<String,Object> student)throws Exception{return obj(analytics.profile(viewer,s(student,"id")).get("metrics"));}
   public static void main(String[] args)throws Exception{
      var home=Files.createTempDirectory("zerde-analytics-");String planId;
      try(var db=new Database(home,true)){
         var service=new Service(db);var teacher=db.get("users","teacher-main");var analytics=new StudentAnalytics(service);
         var group=obj(service.groups(teacher,m("name","Analytics A")));
         var second=copy(teacher);second.put("id","analytics-other-teacher");second.put("name","Other teacher");second.put("login","AnalyticsOtherTeacher");db.put("users",second);
         var otherGroup=obj(service.groups(second,m("name","Analytics B")));
         var a=service.usersSave(teacher,m("login","AnalyticsA","name","Student Alpha","password","analytics-a-test-123","group",group.get("id"),"active",true));
         var b=service.usersSave(teacher,m("login","AnalyticsB","name","Student Beta","password","analytics-b-test-123","group",group.get("id"),"active",true));
         var empty=service.usersSave(teacher,m("login","AnalyticsEmpty","name","Student Empty","password","analytics-empty-123","group",group.get("id"),"active",true));
         var outsider=service.usersSave(second,m("login","AnalyticsOutside","name","Student Outside","password","analytics-outside-123","group",otherGroup.get("id"),"active",true));
         ok(metrics(analytics,teacher,a).get("average")==null,"empty profile has null average, not zero");
         rejects(()->analytics.profile(b,s(a,"id")),"student cannot inspect a classmate profile");
         rejects(()->analytics.profile(second,s(a,"id")),"teacher cannot inspect another teacher's student");
         rejects(()->analytics.group(a,m()),"student cannot access group analytics");
         rejects(()->analytics.group(teacher,m("group",otherGroup.get("id"))),"group selector cannot bypass teacher ownership");
         var first=service.saveTask(teacher,task(s(group,"id"),"Loop check"));
         var zero=submit(service,a,first,0,0);ok(number(metrics(analytics,teacher,a).get("average"),0),"real zero remains a graded result");
         var hundred=submit(service,a,first,1,3);var sixty=submit(service,a,first,1,0);
         var p=analytics.profile(teacher,s(a,"id"));
         ok(number(obj(p.get("metrics")).get("average"),60)&&number(obj(p.get("metrics")).get("attemptCount"),3),"retries count separately but official average uses one latest grade");
         ok(number(obj(p.get("metrics")).get("completedWorks"),1)&&number(obj(p.get("metrics")).get("gradedWorks"),1),"retakes do not duplicate completed work");
         ok(number(obj(p.get("metrics")).get("bestGrade"),100)&&number(obj(p.get("metrics")).get("lastGrade"),60),"best result and last result remain distinct");
         ok(yes(obj(list(p,"topics").get(0)),"insufficientData"),"three retries of one work do not establish independent topic mastery");
         ok(!list(p,"repeatedErrors").isEmpty(),"repeated wrong question has concrete attempt references");
         var versionInput=copy(first);versionInput.put("title","Loop check v2");var version=service.saveTask(teacher,versionInput);submit(service,a,version,0,3);
         ok(number(metrics(analytics,teacher,a).get("average"),40)&&number(metrics(analytics,teacher,a).get("completedWorks"),1),"assignment versions share a single official family result");
         var missingTask=service.saveTask(teacher,task(s(group,"id"),"Unscored import"));
         db.put("attempts",m("id","missing-score-attempt","task",missingTask.get("id"),"family",missingTask.get("family"),"owner",teacher.get("id"),"user",a.get("id"),"student",a.get("name"),"group",group.get("id"),"status","submitted","total",5,"submitted",now(),"details",List.of()));
         p=analytics.profile(teacher,s(a,"id"));
         ok(obj(list(obj(p.get("evidence")),"attempts").stream().map(Util::obj).filter(r->"missing-score-attempt".equals(s(r,"id"))).findFirst().orElseThrow()).get("grade")==null,"missing imported score is not fabricated as zero");
         ok(number(obj(p.get("metrics")).get("average"),40),"missing score is excluded from average");
         var mark=analytics.saveMark(teacher,m("student",a.get("id"),"subject","Java","title","Oral check","type","manual","grade",0,"comment",""));
         ok(number(metrics(analytics,teacher,a).get("average"),20),"zero manual grade participates in average");
         var edit=m("id",mark.get("id"),"revision",mark.get("revision"),"student",a.get("id"),"subject","Java","title","Oral check","type","manual","grade",80,"comment","Reviewed explanation");
         var updated=analytics.saveMark(teacher,edit);
         ok(number(updated.get("revision"),2)&&list(updated,"history").size()==1&&number(obj(list(updated,"history").get(0)).get("grade"),0),"manual update preserves zero, author and prior revision in history");
         ok(yes(updated,"teacherEdited")&&s(updated,"editedBy").equals(s(teacher,"id")),"teacher edit is explicitly protected against course auto-grading");
         rejects(()->analytics.saveMark(teacher,edit),"stale mark revision cannot overwrite another change");
         var missingRevision=copy(edit);missingRevision.remove("revision");rejects(()->analytics.saveMark(teacher,missingRevision),"existing grade update requires revision");
         var clear=copy(edit);clear.put("revision",updated.get("revision"));clear.put("grade",null);clear.put("comment","Recorded in error");var cleared=analytics.saveMark(teacher,clear);
         ok(cleared.get("grade")==null&&number(metrics(analytics,teacher,a).get("average"),40),"cleared grade stays distinct from zero and retains audit history");
         var bad=copy(clear);bad.put("revision",cleared.get("revision"));bad.put("comment","");rejects(()->analytics.saveMark(teacher,bad),"clearing requires an audit reason");
         var malicious=copy(clear);malicious.put("student",outsider.get("id"));rejects(()->analytics.saveMark(teacher,malicious),"grade mutation cannot cross teacher group boundary");
         rejects(()->analytics.saveMark(a,clear),"students cannot change official grades");
         analytics.saveMark(teacher,m("student",a.get("id"),"subject","Java","title","Final semester","type","final","grade",75,"comment","Teacher-confirmed"));
         ok(number(metrics(analytics,teacher,a).get("average"),40)&&number(metrics(analytics,teacher,a).get("officialFinal"),75),"official final mark is shown separately and not double-counted in average");
         var hidden=copy(version);obj(hidden.get("settings")).put("reveal","teacher");db.put("tasks",hidden);
         var own=analytics.profile(a,s(a,"id"));
         var ownRow=list(obj(own.get("evidence")),"attempts").stream().map(Util::obj).filter(r->s(version,"id").equals(s(r,"task"))).findFirst().orElseThrow();
         ok(list(ownRow,"errors").isEmpty()&&!yes(ownRow,"detailsVisible"),"student analytics respects hidden answer reveal policy");
         var teacherRow=list(obj(analytics.profile(teacher,s(a,"id")).get("evidence")),"attempts").stream().map(Util::obj).filter(r->s(version,"id").equals(s(r,"task"))).findFirst().orElseThrow();
         ok(!list(teacherRow,"errors").isEmpty(),"authorized teacher retains concrete error analysis");
         var independent=service.saveTask(teacher,task(s(group,"id"),"Independent loop check"));submit(service,a,independent,1,3);
         var topic=obj(list(analytics.profile(teacher,s(a,"id")),"topics").get(0));
         ok(!yes(topic,"insufficientData")&&number(topic.get("evidenceCount"),2),"topic sufficiency counts distinct graded work, excluding missing grade");
         var journal=analytics.journal(teacher,m("group",group.get("id"),"subject","Java","days",30));
         var jr=list(journal,"rows").stream().map(Util::obj).filter(r->s(a,"id").equals(s(r,"student"))).findFirst().orElseThrow();
         ok(number(jr.get("average"),70)&&list(jr,"cells").stream().map(Util::obj).anyMatch(r->s(mark,"id").equals(s(r,"id"))&&r.get("grade")==null),"server journal deduplicates and keeps cleared marks editable");
         var grouped=analytics.group(teacher,m("group",group.get("id"),"days",30));
         ok(list(grouped,"students").size()==3&&number(obj(grouped.get("metrics")).get("ungradedStudents"),2),"group analytics counts ungraded students without lowering the average");
         ok(number(obj(grouped.get("metrics")).get("average"),70),"group average derives from graded students only");
         var noData=analytics.group(teacher,m("subject","No such subject"));ok(obj(noData.get("metrics")).get("average")==null,"empty subject selection has null group average");
         var course=service.courseSave(teacher,m("title","Course evidence integration","description","Transactional checks","kind","text","published",true,"groups",List.of(group.get("id")),"students",List.of(),"sections",List.of(m("id","course-section","title","Module","lessons",List.of(m("id","course-lesson","title","Sums","topic","Addition","content","Practice adding integers.","question","Two plus two?","expected","4","type","text"))))));
         var lab=new CourseLab(service);lab.checkWork(b,m("course",course.get("id"),"lesson","course-lesson","answer","4","clientId","course-correct"));
         lab.checkWork(b,m("course",course.get("id"),"lesson","course-lesson","answer","0","clientId","course-retry"));
         var courseProfile=analytics.profile(teacher,s(b,"id"));var courseMetric=obj(courseProfile.get("metrics"));
         ok(number(courseMetric.get("attemptCount"),2)&&number(courseMetric.get("average"),100)&&number(courseMetric.get("lastGrade"),0),"course trial history contributes to metrics without duplicating the best official mark");
         ok(list(obj(courseProfile.get("evidence")),"courseAttempts").size()==2&&list(courseProfile,"officialRows").size()==1,"course attempts are inspectable evidence and not extra official grade rows");
         var courseMark=obj(list(obj(courseProfile.get("evidence")),"marks").get(0));
         var courseClear=analytics.saveMark(teacher,m("id",courseMark.get("id"),"revision",courseMark.get("revision"),"student",b.get("id"),"subject",courseMark.get("subject"),"title",courseMark.get("title"),"type",courseMark.get("type"),"grade",null,"comment","Teacher withheld score pending review"));
         lab.checkWork(b,m("course",course.get("id"),"lesson","course-lesson","answer","4","clientId","course-after-override"));
         ok(db.get("journalMarks",s(courseClear,"id")).get("grade")==null&&metrics(analytics,teacher,b).get("average")==null,"course recheck cannot overwrite a teacher-cleared nullable grade");
         var changedCourse=copy(course);obj(list(obj(list(changedCourse,"sections").get(0)),"lessons").get(0)).put("question","What is 2 + 2? Explain the format.");service.courseSave(teacher,changedCourse);
         var afterEdit=analytics.profile(teacher,s(b,"id"));ok(yes(obj(list(obj(afterEdit.get("evidence")),"marks").get(0)),"outdated")&&obj(list(afterEdit,"topics").get(0)).get("average")==null,"changed course revision is historical evidence, not current mastery");
         rejects(()->analytics.plan(teacher,m("student",empty.get("id"),"days",7)),"plan generation refuses invented learning evidence");
         rejects(()->analytics.plan(teacher,m("student",a.get("id"),"days",8)),"unsupported plan duration rejected");
         var plan=analytics.plan(teacher,m("student",a.get("id"),"days",7,"language","ru"));planId=s(plan,"id");
         var reused=analytics.plan(teacher,m("student",a.get("id"),"days",7,"language","ru"));
         ok(s(reused,"id").equals(planId)&&list(plan,"steps").size()==7,"unchanged evidence reuses the seven-day plan without duplicates");
         ok(s(plan,"source").equals("evidence-rules")&&s(plan,"notice").contains("не является ответом ИИ"),"local schedule is honestly labelled and does not impersonate an AI response");
         var kk=analytics.plan(teacher,m("student",a.get("id"),"days",14,"language","kk"));var en=analytics.plan(teacher,m("student",a.get("id"),"days",30,"language","en"));
         ok(list(kk,"steps").size()==14&&s(obj(list(kk,"steps").get(0)),"goal").contains("тақырыбын"),"fourteen-day plan has Kazakh goals and criteria");
         ok(list(en,"steps").size()==30&&s(obj(list(en,"steps").get(0)),"goal").startsWith("Review"),"thirty-day plan has English goals and criteria");
         var step=obj(list(plan,"steps").get(0));String selected=s(obj(list(step,"suggestedTasks").get(0)),"id");
         var request=m("student",a.get("id"),"plan",planId,"step",step.get("id"),"task",selected);
         rejects(()->analytics.assign(a,request),"student cannot publish a study-plan assignment");
         rejects(()->analytics.assign(second,request),"another teacher cannot publish this student's plan");
         var assigned=analytics.assign(teacher,request);var again=analytics.assign(teacher,request);String assignmentId=s(obj(assigned.get("assignment")),"id");
         ok(s(obj(again.get("assignment")),"id").equals(assignmentId)&&yes(again,"reused"),"assignment retry is idempotent");
         var assignedTask=db.get("tasks",assignmentId);
         ok(service.available(a,assignedTask)&&!service.available(b,assignedTask)&&yes(assignedTask,"published"),"approved plan task is genuinely published to only the selected student");
         ok(!StudentAnalytics.family(assignedTask).equals(StudentAnalytics.family(db.get("tasks",selected))),"follow-up task has its own family without overwriting original attempts");
         submit(service,a,assignedTask,1,3);
         var current=analytics.profile(teacher,s(a,"id"));var savedPlan=list(current,"plans").stream().map(Util::obj).filter(v->planId.equals(s(v,"id"))).findFirst().orElseThrow();
         ok(number(obj(savedPlan.get("evaluation")).get("completed"),1)&&number(obj(savedPlan.get("evaluation")).get("currentAverage"),100)&&!yes(obj(savedPlan.get("evaluation")),"causalConclusion"),"plan reevaluation uses actual follow-up work without claiming causation");
         var studentPlan=analytics.plan(a,m("student",a.get("id"),"days",7,"language","en"));
         ok(list(studentPlan,"steps").stream().map(Util::obj).allMatch(v->list(v,"suggestedTasks").isEmpty()),"student plan hides teacher-only unpublished task suggestions");
         var originalGroup=a.get("group");var transferred=db.get("users",s(a,"id"));transferred.put("group",otherGroup.get("id"));db.put("users",transferred);
         rejects(()->analytics.profile(teacher,s(a,"id")),"group transfer immediately revokes previous teacher profile access");
         ok(analytics.marks(teacher).stream().noneMatch(v->s(a,"id").equals(s(v,"student"))),"group transfer removes old marks from teacher state");
         transferred.put("group",originalGroup);db.put("users",transferred);
         var historical=copy(a);historical.put("group",otherGroup.get("id"));
         var alienTask=service.saveTask(second,task(s(otherGroup,"id"),"Prior teacher work"));
         db.put("attempts",m("id","alien-history","task",alienTask.get("id"),"family",alienTask.get("family"),"owner",second.get("id"),"user",a.get("id"),"group",otherGroup.get("id"),"status","submitted","score",5,"total",5,"submitted",now(),"details",List.of()));
         ok(!Json.write(analytics.profile(teacher,s(a,"id"))).contains("alien-history"),"current teacher cannot read the previous teacher's historical assessment");
         var forecastRows=new ArrayList<Map<String,Object>>();for(int i=0;i<6;i++)forecastRows.add(m("id","f"+i,"family","f"+i,"task","f"+i,"type","quiz","subject","Java","grade",50+i*5,"date",now()-(12-i*2)*LearningEvidence.DAY));
         ok(yes(LearningEvidence.forecast(forecastRows),"available"),"forecast requires enough comparable independent work across dates");
         forecastRows.get(0).put("subject","Different");ok(!yes(LearningEvidence.forecast(forecastRows),"available"),"forecast refuses mixed-subject extrapolation");
         var pdf=analytics.pdf(teacher,s(a,"id"));byte[] bytes=Base64.getDecoder().decode(s(pdf,"data"));
         try(var document=Loader.loadPDF(bytes)){ok(document.getNumberOfPages()>0,"personal PDF renders with bundled Cyrillic font on Linux");}
         var export=analytics.exportJournal(teacher,m("format","xlsx","group",group.get("id"),"subject","Java"));
         boolean xml=false;try(var zip=new ZipInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(s(export,"data"))))){for(ZipEntry entry;(entry=zip.getNextEntry())!=null;)if(entry.getName().equals("xl/worksheets/sheet1.xml")){String sheet=new String(zip.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);xml=sheet.contains("Student Alpha")&&!sheet.contains("Student Outside");}}
         ok(xml,"XLSX is generated from authorized server-side rows");
         var journalPdf=analytics.exportJournal(teacher,m("format","pdf","group",group.get("id")));try(var document=Loader.loadPDF(Base64.getDecoder().decode(s(journalPdf,"data")))){ok(document.getNumberOfPages()>0,"journal PDF export is portable");}
         var snapshot=db.backup();ok(list(snapshot,"learningPlans").size()>=4,"backup includes all new learning plans");
         var restoreHome=Files.createTempDirectory("zerde-analytics-restore-");try(var restored=new Database(restoreHome,true)){restored.restore(snapshot);ok(restored.all("learningPlans").stream().anyMatch(v->planId.equals(s(v,"id"))),"backup restore preserves plan-to-task links");}
      }
      try(var db=new Database(home,true)){
         var service=new Service(db);ok(db.all("learningPlans").stream().anyMatch(v->planId.equals(s(v,"id"))),"learning plans persist after database reopen");
         ok(db.all("journalMarks").stream().anyMatch(v->v.get("grade")==null&&list(v,"history").size()==2),"nullable marks and change history persist after reopen");
      }
      System.out.println("AnalyticsTest: "+count+" checks passed; isolated H2 only, no real AI calls.");
   }
}
