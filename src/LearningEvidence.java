/*
 * Учебное описание ZerdeAI (RU).
 * Чистые воспроизводимые расчёты учебной аналитики: средние, текущие работы, темы, динамика и повторяющиеся ошибки. Здесь нет обращения к языковой модели.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
import java.util.*;

/** Pure, deterministic calculations. Missing scores never become a zero. */
final class LearningEvidence extends Util {
   private LearningEvidence() { }
   static final long DAY = 86_400_000L;
   static final Comparator<Map<String,Object>> ORDER = Comparator
      .comparingLong((Map<String,Object> row) -> lng(row.get("date")))
      .thenComparing(row -> s(row,"id"));

   static boolean graded(Map<String,Object> row) {
      return row.get("grade") instanceof Number number && Double.isFinite(number.doubleValue())
         && number.doubleValue() >= 0 && number.doubleValue() <= 100;
   }
   static double rounded(double value) { return Math.round(value * 10.0) / 10.0; }
   /* Пояснение RU: Среднее только по конечным числам 0–100. Пустое значение не превращается в ноль; пустая выборка возвращает null. */
   static Double average(Collection<Map<String,Object>> rows) {
      var values = rows.stream().filter(LearningEvidence::graded).mapToDouble(r -> ((Number)r.get("grade")).doubleValue());
      var average = values.average();
      return average.isPresent() ? rounded(average.getAsDouble()) : null;
   }
   /* Пояснение RU: Определяет идентичность учебной работы, чтобы пересдачи не увеличивали число официальных работ. */
   static String workKey(Map<String,Object> row) {
      return yes(row,"manual") || "mark".equals(s(row,"source")) || "course".equals(s(row,"source"))
         ? "mark:"+s(row,"id") : "task:"+(s(row,"family").isBlank() ? s(row,"task") : s(row,"family"));
   }
   static List<Map<String,Object>> rows(Map<String,Object> evidence) {
      var rows = new ArrayList<Map<String,Object>>();
      for (String key : List.of("attempts","courseAttempts","marks")) for (Object value : list(evidence,key)) rows.add(obj(value));
      rows.sort(ORDER);
      return rows;
   }
   /* Пояснение RU: Выбирает текущую запись каждой работы. Сырые course-attempt используются для истории, а оценку курса представляет journalMarks. */
   static List<Map<String,Object>> official(Collection<Map<String,Object>> rows) {
      var ordered = new ArrayList<>(rows); ordered.sort(ORDER);
      var works = new LinkedHashMap<String,Map<String,Object>>();
      for (var row : ordered) if(!"course-attempt".equals(s(row,"source"))) works.put(workKey(row),row);
      var result = new ArrayList<>(works.values()); result.sort(ORDER); return result;
   }
   static List<Map<String,Object>> filter(Collection<Map<String,Object>> rows, String subject, long from, long to) {
      return rows.stream().filter(r -> (subject.isBlank() || subject.equals(s(r,"subject")))
         && lng(r.get("date")) >= from && (to == 0 || lng(r.get("date")) < to)).toList();
   }
   static List<Map<String,Object>> nonFinal(Collection<Map<String,Object>> rows) {
      return rows.stream().filter(r -> !"final".equals(s(r,"type"))).toList();
   }
   /* Пояснение RU: Собирает среднее, количество работ/попыток, лучший и последний результат. Обычное среднее исключает итоговую оценку. */
   static Map<String,Object> metrics(Map<String,Object> evidence) {
      var rows = rows(evidence); var official = official(rows); var graded = nonFinal(official).stream().filter(LearningEvidence::graded).toList();
      var attempts = list(evidence,"attempts");
      var representedCourseMarks=new HashSet<String>();for(Object value:list(evidence,"courseAttempts"))representedCourseMarks.add(s(obj(value),"mark"));
      var gradedAttempts = rows.stream().filter(LearningEvidence::graded).filter(r -> !"final".equals(s(r,"type")))
         .filter(r->!"course".equals(s(r,"source"))||!representedCourseMarks.contains(s(r,"id"))).toList();
      Number best = gradedAttempts.stream().map(r -> (Number)r.get("grade")).max(Comparator.comparingDouble(Number::doubleValue)).orElse(null);
      Number last = gradedAttempts.isEmpty() ? null : (Number)gradedAttempts.get(gradedAttempts.size()-1).get("grade");
      long courseAttempts = list(evidence,"courseAttempts").size();
      return m("average",average(graded),"attemptCount",attempts.size()+courseAttempts,"taskAttemptCount",attempts.size(),
         "courseAttemptCount",courseAttempts,"completedWorks",official.stream().filter(r -> !"final".equals(s(r,"type"))).count(),
         "gradedWorks",graded.size(),"bestGrade",best,"lastGrade",last,"pendingWorks",list(evidence,"pending").size(),
         "errorCount",rows.stream().anyMatch(r->r.get("errorCount") instanceof Number)?rows.stream().mapToLong(r -> lng(r.get("errorCount"))).sum():null,"errorDataComplete",rows.stream().allMatch(r->r.get("errorCount") instanceof Number),"policy","latest-submitted-per-task-family; course-best-current-revision; manual-current",
         "officialFinal",official.stream().filter(r -> "final".equals(s(r,"type"))).filter(LearningEvidence::graded).reduce((a,b)->b).map(r->r.get("grade")).orElse(null));
   }
   /* Пояснение RU: Средние по предметам рассчитывает из текущих неитоговых записей работ. */
   static List<Map<String,Object>> subjects(Collection<Map<String,Object>> rows) {
      var groups = new TreeMap<String,List<Map<String,Object>>>();
      for (var row : nonFinal(official(rows))) groups.computeIfAbsent(s(row,"subject"),k -> new ArrayList<>()).add(row);
      var result = new ArrayList<Map<String,Object>>();
      groups.forEach((name,items) -> result.add(m("name",name,"average",average(items),"count",items.stream().filter(LearningEvidence::graded).count(),"attemptIds",items.stream().map(r->s(r,"id")).toList())));
      return result;
   }
   /* Пояснение RU: Группирует по предмету и теме. Для подтверждения нужны две разные актуальные оценённые работы. Среднее от 80 означает confirmed, от 50 до 80 — developing, ниже 50 — review; needsReview включается ниже 70. */
   static List<Map<String,Object>> topics(Collection<Map<String,Object>> rows) {
      var groups = new TreeMap<String,List<Map<String,Object>>>();
      for (var row : nonFinal(rows)) if (!s(row,"topic").isBlank())
         groups.computeIfAbsent(s(row,"subject")+"\u0000"+s(row,"topic"),key -> new ArrayList<>()).add(row);
      var result = new ArrayList<Map<String,Object>>();
      for (var items : groups.values()) {
         var official = official(items); var grades = official.stream().filter(LearningEvidence::graded).filter(r->!yes(r,"outdated")).toList();
         Double average = average(grades); boolean insufficient = grades.size() < 2;
         result.add(m("name",s(items.get(0),"topic"),"subject",s(items.get(0),"subject"),"average",average,
            "errorCount",items.stream().anyMatch(r->r.get("errorCount") instanceof Number)?items.stream().mapToLong(r -> lng(r.get("errorCount"))).sum():null,"errorDataComplete",items.stream().allMatch(r->r.get("errorCount") instanceof Number),"evidenceCount",grades.size(),
            "attemptCount",items.size(),"outdatedEvidenceCount",items.stream().filter(r->yes(r,"outdated")).count(),"insufficientData",insufficient,"needsReview",average != null && average < 70,
            "status",insufficient ? "insufficient" : average >= 80 ? "confirmed" : average >= 50 ? "developing" : "review",
            "attemptIds",items.stream().map(r -> s(r,"id")).toList(),"materials",List.of(),"suggestedTasks",List.of()));
      }
      return result;
   }
   /* Пояснение RU: Сортирует результаты по времени и строит точки результата и текущего среднего с учётом правил официальных записей. */
   static List<Map<String,Object>> trend(Collection<Map<String,Object>> rows) {
      var result = new ArrayList<Map<String,Object>>(); var seen = new ArrayList<Map<String,Object>>();
      for (var row : rows.stream().sorted(ORDER).filter(LearningEvidence::graded).filter(r -> !"final".equals(s(r,"type"))).toList()) {
         seen.add(row);
         result.add(m("id",row.get("id"),"date",row.get("date"),"grade",row.get("grade"),"title",row.get("title"),"subject",row.get("subject"),"average",average(official(seen))));
      }
      return result;
   }
   /* Пояснение RU: Сопоставляет предмет, тему и текст ошибочного вопроса. Повтор подтверждается более чем одной различной завершённой попыткой. */
   static List<Map<String,Object>> repeatedErrors(Collection<Map<String,Object>> rows) {
      var groups = new LinkedHashMap<String,Map<String,Object>>();
      for (var row : rows) for (Object value : list(row,"errors")) {
         var error = obj(value); String text = s(error,"question").replaceAll("\\s+"," ").strip();
         if (text.isBlank()) continue;
         String key = s(row,"subject")+"\u0000"+s(row,"topic")+"\u0000"+text;
         var entry = groups.computeIfAbsent(key,k -> m("question",text,"subject",row.get("subject"),"topic",row.get("topic"),"attemptIds",new ArrayList<>(),"count",0));
         var ids = list(entry,"attemptIds"); if (!ids.contains(s(row,"id"))) { ids.add(s(row,"id")); entry.put("count",ids.size()); }
      }
      return groups.values().stream().filter(r -> lng(r.get("count")) > 1).sorted(Comparator.comparingLong(r -> -lng(r.get("count")))).toList();
   }
   /* Пояснение RU: Включает линейную экстраполяцию следующего результата только при достаточной сопоставимой истории. Это расчётный диапазон, не официальная итоговая оценка и не калиброванная вероятность. */
   static Map<String,Object> forecast(Collection<Map<String,Object>> rows) {
      var graded = nonFinal(official(rows)).stream().filter(LearningEvidence::graded).filter(r->!yes(r,"outdated")).sorted(ORDER).toList();
      var base = m("available",false,"reason","insufficient-data","sampleSize",graded.size(),"minimumWorks",6,"minimumDays",7,"officialGrade",false);
      // Mixing subjects or work types cannot substantiate a forecast of one outcome.
      if (graded.size() < 6 || graded.stream().map(r->s(r,"subject")).distinct().count()!=1 || graded.stream().map(r->s(r,"type")).distinct().count()!=1) return base;
      long first=lng(graded.get(0).get("date")), last=lng(graded.get(graded.size()-1).get("date"));
      if (last-first < 7*DAY || graded.stream().map(r->lng(r.get("date"))/DAY).distinct().count()<4) return base;
      double xMean=graded.stream().mapToDouble(r->(lng(r.get("date"))-first)/(double)DAY).average().orElse(0), yMean=graded.stream().mapToDouble(r->((Number)r.get("grade")).doubleValue()).average().orElse(0);
      double xx=0,xy=0;
      for(var row:graded){double x=(lng(row.get("date"))-first)/(double)DAY-xMean;xx+=x*x;xy+=x*(((Number)row.get("grade")).doubleValue()-yMean);}
      if(xx<=0)return base;
      double slope=xy/xx,intercept=yMean-slope*xMean,sse=0;
      for(var row:graded){double expected=intercept+slope*(lng(row.get("date"))-first)/(double)DAY;double error=((Number)row.get("grade")).doubleValue()-expected;sse+=error*error;}
      double future=(last-first)/(double)DAY+7,prediction=intercept+slope*future;
      double uncertainty=2.57*Math.sqrt(sse/(graded.size()-2)*(1+1.0/graded.size()+Math.pow(future-xMean,2)/xx));
      base.putAll(m("available",true,"reason","linear-extrapolation-not-final-grade","value",rounded(Math.max(0,Math.min(100,prediction))),
         "low",rounded(Math.max(0,Math.min(100,prediction-uncertainty))),"high",rounded(Math.max(0,Math.min(100,prediction+uncertainty))),
         "horizonDays",7,"method","ordinary-least-squares; conservative residual range; not a calibrated probability",
         "subject",s(graded.get(0),"subject"),"type",s(graded.get(0),"type"),"attemptIds",graded.stream().map(r->s(r,"id")).toList()));
      return base;
   }
}
