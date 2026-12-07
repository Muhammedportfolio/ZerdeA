/*
 * Учебное описание ZerdeAI (RU).
 * Создаёт расписание индивидуального обучения по прозрачным правилам и связывает шаги с реальными заданиями. Сохранённый план evidence-rules отличается от текстового плана в ИИ-отчёте.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
import java.util.*;
import java.nio.charset.StandardCharsets;

/** Evidence-based schedules are explicitly labelled; only teachers can publish assignments. */
final class LearningPlans extends Util {
   final StudentAnalytics analytics;
   final Service service;
   LearningPlans(StudentAnalytics analytics){this.analytics=analytics;this.service=analytics.service;}
   static String key(String... values){return UUID.nameUUIDFromBytes(String.join("|",values).getBytes(StandardCharsets.UTF_8)).toString();}

   /* Пояснение RU: Составляет расписание на 7/14/30 дней по темам с меньшим средним. Это прозрачные правила source=evidence-rules, а не ответ языковой модели. */
   Map<String,Object> create(Map<String,Object> viewer,Map<String,Object> data)throws Exception{
      synchronized(service){
         String student=req(data,"student",60);int days=n(data.get("days"));check(Set.of(7,14,30).contains(days),"План: 7, 14 или 30 дней");
         String lang=s(data,"language");if(lang.isBlank())lang=StudentAnalytics.language(viewer);check(Set.of("ru","kk","en").contains(lang),"Язык: ru, kk или en");
         var profile=analytics.profile(viewer,student);var evidence=obj(profile.get("evidence"));var rows=LearningEvidence.rows(evidence);
         var topics=list(profile,"topics").stream().map(Util::obj).filter(t->t.get("average") instanceof Number).sorted(Comparator.comparingDouble(t->((Number)t.get("average")).doubleValue())).toList();
         // Some legacy manual marks have a subject but no topic. Use the known subject without inventing a topic mastery score.
         if(topics.isEmpty()){
            var fallback=new ArrayList<Map<String,Object>>();for(var subject:LearningEvidence.subjects(rows))if(subject.get("average") instanceof Number&&!s(subject,"name").isBlank())fallback.add(m("name",subject.get("name"),"subject",subject.get("name"),"average",subject.get("average"),"attemptIds",subject.get("attemptIds"),"insufficientData",true,"suggestedTasks",List.of()));
            topics=fallback;
         }
         check(!topics.isEmpty(),StudentAnalytics.text(lang,"Недостаточно данных: сначала завершите хотя бы одну оцениваемую работу.","Дерек жеткіліксіз: алдымен кемінде бір бағаланатын жұмысты аяқтаңыз.","Insufficient data: complete at least one assessed work item first."));
         String group=s(profile,"groupId");check(!group.isBlank(),StudentAnalytics.text(lang,"Для назначения плана нужен учебный класс или группа.","Жоспар тағайындау үшін оқу тобы қажет.","A learning group is required for a study plan."));
         String owner=s(service.db.get("groups",group),"owner");String revision=s(profile,"revision");
         var taskCatalog=tasks();
         for(var topic:topics){
            var suggested=taskCatalog.values().stream().filter(t->owner.equals(s(t,"owner"))&&!yes(t,"trashed")&&s(t,"learningPlan").isBlank()&&s(topic,"subject").equals(s(t,"subject"))
               && (s(topic,"name").equals(s(t,"topic"))||s(topic,"name").equals(s(topic,"subject"))))
               .sorted(Comparator.comparing(t->s(t,"title"))).limit(8).map(t->m("id",t.get("id"),"title",t.get("title"),"type",t.get("type"))).toList();
            topic.put("suggestedTasks",suggested);
         }
         String planId=key("learning-plan-v1",student,s(viewer,"id"),revision,Integer.toString(days),lang);
         for(var saved:service.db.all("learningPlans"))if(planId.equals(s(saved,"id")))return view(saved,rows,tasks(),"teacher".equals(s(viewer,"role")));
         var steps=new ArrayList<Object>();int topicCount=Math.min(topics.size(),7);
         for(int day=1;day<=days;day++){
            var topic=topics.get((day-1)%topicCount);String name=s(topic,"name");int phase=((day-1)/topicCount)%4;
            String goal=phase==0?StudentAnalytics.text(lang,"Повторите тему «"+name+"» и объясните ключевое правило своими словами.","«"+name+"» тақырыбын қайталап, негізгі ережені өз сөзіңізбен түсіндіріңіз.","Review “"+name+"” and explain the key rule in your own words."):
               phase==1?StudentAnalytics.text(lang,"Разберите свою работу по теме «"+name+"»: найдите неверный шаг и объясните исправление.","«"+name+"» тақырыбындағы жұмысыңызды талдаңыз: қате қадамды тауып, түзетуді түсіндіріңіз.","Review your work on “"+name+"”: identify an incorrect step and explain the correction."):
               phase==2?StudentAnalytics.text(lang,"Выполните дополнительное упражнение по теме «"+name+"» без готового решения.","«"+name+"» тақырыбы бойынша қосымша жаттығуды дайын шешімсіз орындаңыз.","Complete an additional exercise on “"+name+"” without a ready-made solution."):
               StudentAnalytics.text(lang,"Пройдите повторную проверку по теме «"+name+"» и сравните ошибки с предыдущей работой.","«"+name+"» тақырыбы бойынша қайта тексеруден өтіп, қателерді алдыңғы жұмыспен салыстырыңыз.","Take a follow-up assessment on “"+name+"” and compare errors with your earlier work.");
            String criterion=phase==0?StudentAnalytics.text(lang,"Объяснить правило и привести два собственных примера; преподаватель проверяет объяснение.","Ережені түсіндіріп, екі жеке мысал келтіру; түсіндірмені оқытушы тексереді.","Explain the rule and give two original examples for teacher review."):
               phase==1?StudentAnalytics.text(lang,"Записать причину ошибки и исправленный ход решения. Если ошибок нет, обосновать правильный ответ.","Қате себебін және түзетілген шешу жолын жазу. Қате болмаса, дұрыс жауапты негіздеу.","Record the error and corrected reasoning; if no error exists, justify the correct answer."):
               StudentAnalytics.text(lang,"Цель: не менее 80/100 в назначенной проверке; объяснить исправленные ошибки. Это целевой критерий, а не достигнутый результат.","Мақсат: тағайындалған тексеруде кемінде 80/100; түзетілген қателерді түсіндіру. Бұл қол жеткізілген нәтиже емес, мақсат.","Target: at least 80/100 in the assigned assessment and an explanation of corrections. This is a target, not a recorded result.");
            steps.add(m("id",key(planId,Integer.toString(day)),"day",day,"topic",name,"subject",topic.get("subject"),"goal",goal,"criterion",criterion,"attemptIds",topic.get("attemptIds"),"suggestedTasks",topic.getOrDefault("suggestedTasks",List.of()),"materials",topic.getOrDefault("materials",List.of()),"baselineGrade",topic.get("average"),"insufficientData",topic.get("insufficientData"),"assignment",null));
         }
         var plan=m("id",planId,"student",student,"group",group,"owner",owner,"viewer",s(viewer,"id"),"days",days,"created",now(),"revision",revision,"language",lang,"source","evidence-rules","schemaVersion",1,"steps",steps,
            "notice",StudentAnalytics.text(lang,"План составлен по сохранённым результатам с помощью прозрачных правил. Он не является ответом ИИ-провайдера. Назначения публикует преподаватель.","Жоспар сақталған нәтижелер бойынша ашық ережелермен жасалды. Ол ЖИ провайдерінің жауабы емес. Тапсырмаларды оқытушы жариялайды.","This plan uses transparent rules applied to saved results. It is not an AI-provider response. A teacher publishes assignments."));
         service.db.put("learningPlans",plan);return view(plan,rows,tasks(),"teacher".equals(s(viewer,"role")));
      }
   }
   Map<String,Map<String,Object>> tasks()throws Exception{var tasks=new HashMap<String,Map<String,Object>>();for(var task:service.db.all("tasks"))tasks.put(s(task,"id"),task);return tasks;}

   /* Пояснение RU: Преподаватель публикует или связывает персональное задание со шагом плана. Повторный запрос использует уже связанное назначение. */
   Map<String,Object> assign(Map<String,Object> viewer,Map<String,Object> data)throws Exception{
      synchronized(service){
         teacher(viewer);String lang=StudentAnalytics.language(viewer),student=req(data,"student",60);var profile=analytics.profile(viewer,student);
         var plan=service.db.get("learningPlans",req(data,"plan",60));
         check(student.equals(s(plan,"student"))&&s(viewer,"id").equals(s(plan,"owner"))&&s(profile,"groupId").equals(s(plan,"group")),StudentAnalytics.text(lang,"Нет доступа к плану","Жоспарға рұқсат жоқ","Plan access denied"));
         String stepId=req(data,"step",60);var step=list(plan,"steps").stream().map(Util::obj).filter(s->stepId.equals(s(s,"id"))).findFirst().orElseThrow(()->new IllegalArgumentException("Шаг не найден"));
         String taskId=req(data,"task",60);
         check(list(step,"suggestedTasks").stream().map(Util::obj).anyMatch(t->taskId.equals(s(t,"id"))),StudentAnalytics.text(lang,"Задание не входит в рекомендации этого шага","Тапсырма осы қадамның ұсыныстарына кірмейді","This task is not among this step's recommendations"));
         var source=service.owned(viewer,"tasks",taskId);check(!yes(source,"trashed"),"Исходное задание удалено");
         check(s(source,"subject").equals(s(step,"subject"))&&(s(source,"topic").equals(s(step,"topic"))||s(step,"topic").equals(s(step,"subject"))),StudentAnalytics.text(lang,"Исходное задание изменилось. Составьте новый план перед назначением.","Бастапқы тапсырма өзгерді. Тағайындау алдында жаңа жоспар жасаңыз.","The source task has changed. Create a new plan before assigning it."));
         // A deterministic link recovers a completed assignment after a network retry or a failed plan write.
         for(var task:service.db.all("tasks"))if(s(plan,"id").equals(s(task,"learningPlan"))&&stepId.equals(s(task,"learningStep"))){
            check(taskId.equals(s(task,"sourceTask")),"Для шага уже назначено другое задание");
            step.put("assignment",m("id",task.get("id"),"title",task.get("title"),"assignedAt",task.get("created")));service.db.put("learningPlans",plan);
            return m("plan",view(plan,LearningEvidence.rows(obj(profile.get("evidence"))),tasks(),true),"assignment",m("id",task.get("id"),"title",task.get("title")),"reused",true);
         }
         var task=copy(source);for(String key:List.of("id","family","version","created","updated"))task.remove(key);
         task.put("id","");task.put("title",StudentAnalytics.text(lang,"Индивидуально: ","Жеке тапсырма: ","Individual: ")+s(source,"title"));
         if(s(task,"title").length()>300)task.put("title",s(task,"title").substring(0,300));
         task.put("published",true);task.put("learningPlan",s(plan,"id"));task.put("learningStep",stepId);task.put("sourceTask",taskId);
         var settings=copy(obj(source.get("settings")));settings.put("groups",List.of());settings.put("students",List.of(student));settings.put("attempts",2);settings.put("deadline",now()+Math.max(1,lng(step.get("day")))*LearningEvidence.DAY);settings.put("reveal","immediate");task.put("settings",settings);
         var saved=service.saveTask(viewer,task);
         step.put("assignment",m("id",saved.get("id"),"title",saved.get("title"),"assignedAt",now()));plan.put("updated",now());service.db.put("learningPlans",plan);
         return m("plan",view(plan,LearningEvidence.rows(obj(profile.get("evidence"))),tasks(),true),"assignment",m("id",saved.get("id"),"title",saved.get("title")),"reused",false);
      }
   }
   /* Пояснение RU: Сопоставляет план с последующими результатами и доступностью заданий. Изменение результатов не доказывает само по себе причинный эффект рекомендации. */
   static Map<String,Object> view(Map<String,Object> saved,List<Map<String,Object>> evidence,Map<String,Map<String,Object>> tasks,boolean teacher){
      var plan=copy(saved);String lang=s(plan,"language");var baselines=new ArrayList<Map<String,Object>>();var results=new ArrayList<Map<String,Object>>();int assigned=0,completed=0;
      for(Object value:list(plan,"steps")){
         var step=obj(value);if(!teacher)step.put("suggestedTasks",List.of());
         if(!(step.get("assignment") instanceof Map))continue;var assignment=obj(step.get("assignment"));String id=s(assignment,"id");var task=tasks.get(id);assigned++;
         if(task==null){assignment.put("status","unavailable");continue;}
         var attempts=evidence.stream().filter(r->id.equals(s(r,"task"))).sorted(LearningEvidence.ORDER).toList();
         if(attempts.isEmpty()){assignment.put("status",yes(task,"trashed")?"unavailable":"assigned");continue;}
         var latest=attempts.get(attempts.size()-1);assignment.put("status","completed");assignment.put("grade",latest.get("grade"));assignment.put("attemptId",latest.get("id"));completed++;
         if(LearningEvidence.graded(latest)){results.add(latest);if(step.get("baselineGrade") instanceof Number)baselines.add(m("grade",step.get("baselineGrade")));}
      }
      Double baseline=LearningEvidence.average(baselines),result=LearningEvidence.average(results);
      plan.put("evaluation",m("assigned",assigned,"completed",completed,"baselineAverage",baseline,"currentAverage",result,"delta",baseline!=null&&result!=null?LearningEvidence.rounded(result-baseline):null,"hasFollowupEvidence",!results.isEmpty(),"causalConclusion",false,
         "note",StudentAnalytics.text(lang,"Сравнение описывает результаты дополнительных заданий. Оно само по себе не доказывает, что изменение вызвано рекомендациями.","Салыстыру қосымша тапсырмалар нәтижесін сипаттайды. Ол өзгеріске ұсыныстар себеп болғанын өздігінен дәлелдемейді.","This comparison describes follow-up results; it does not establish that recommendations caused the change.")));
      return plan;
   }
}
