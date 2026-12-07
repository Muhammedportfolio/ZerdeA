/*
 * Учебное описание ZerdeAI (RU).
 * Координация звонков с переводом: участники, согласия, временные Gemini-токены и очереди аудиофрагментов в памяти. Аудио этого механизма не сохраняется в учебную базу.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Short-lived, in-memory call coordination. Audio chunks are never persisted. */
final class VoiceCalls extends Util {
   private static final long IDLE_TIMEOUT_MS = 2L * 60L * 1000L;
   private static final int MAX_QUEUE = 12;
   private final Service service;
   private final ConcurrentHashMap<String, Call> calls = new ConcurrentHashMap<>();

   VoiceCalls(Service service) { this.service = service; }

   /* Пояснение RU: Проверяет участников и настройки перевода, создаёт временное состояние приглашения в памяти. */
   synchronized Map<String,Object> start(Map<String,Object> user, Map<String,Object> input) throws Exception {
      expire();
      String chatId=req(input,"chat",60);
      Map chat=this.service.db.get("chats",chatId);
      String uid=s(user,"id");
      Map prefs=this.service.translationSettings(user);
      check(yes(prefs,"translate_calls"),"Включите звонки с переводом в настройках переводчика.");
      check(s(chat,"teacher").equals(uid)||s(chat,"student").equals(uid),"Нет доступа к этому чату");
      validParticipants(s(chat,"teacher"),s(chat,"student"));
      String peerId=s(chat,s(chat,"teacher").equals(uid)?"student":"teacher");
      check(this.calls.values().stream().noneMatch(c -> c.has(uid)||c.has(peerId)),"Вы или собеседник уже участвуете в другом звонке");
      Map cfg=this.service.ai.config(s(chat,"teacher"));
      check(s(cfg,"provider").equals("gemini")&&!s(cfg,"key").isBlank(),"Для звонка преподавателю нужно настроить Gemini API в настройках ИИ.");
      String id=id();
      Call c=new Call(id,chatId,s(chat,"teacher"),s(chat,"student"),uid,now());
      if(yes(prefs,"call_audio_consent"))c.consent.put(uid,now());
      this.calls.put(id,c);
      return c.publicFor(uid);
   }

   synchronized Map<String,Object> accept(Map<String,Object> user, Map<String,Object> input) throws Exception {
      Call c=owned(req(input,"call",60),s(user,"id"));
      check(!s(user,"id").equals(c.initiator),"Звонок уже запущен вами");
      check(yes(this.service.translationSettings(user),"translate_calls"),"Включите звонки с переводом в настройках переводчика.");
      check(Boolean.TRUE.equals(input.get("audioConsent"))||yes(this.service.translationSettings(user),"call_audio_consent"),"Нужно подтвердить передачу микрофона сервису перевода в звонках или отметить согласие в настройках.");
      c.accepted.add(s(user,"id"));
      c.consent.put(s(user,"id"),now());
      c.expires=now()+IDLE_TIMEOUT_MS;
      return c.publicFor(s(user,"id"));
   }

   synchronized Map<String,Object> consent(Map<String,Object> user, Map<String,Object> input) throws Exception {
      Call c=owned(req(input,"call",60),s(user,"id"));
      check(yes(this.service.translationSettings(user),"translate_calls"),"Включите звонки с переводом в настройках переводчика.");
      check(Boolean.TRUE.equals(input.get("audioConsent"))||yes(this.service.translationSettings(user),"call_audio_consent"),"Нужно подтвердить передачу микрофона сервису перевода в звонках или отметить согласие в настройках.");
      c.accepted.add(s(user,"id"));
      c.consent.put(s(user,"id"),now());
      c.expires=now()+IDLE_TIMEOUT_MS;
      return c.publicFor(s(user,"id"));
   }

   Map<String,Object> token(Map<String,Object> user, Map<String,Object> input) throws Exception {
      final Call call;final String target,uid=s(user,"id");
      synchronized(this) {
         call=owned(req(input,"call",60),uid);
         check(call.ready(),"Ожидаем, пока собеседник примет звонок и согласится передавать звук.");
         check(yes(this.service.translationSettings(user),"translate_calls"),"Включите звонки с переводом в настройках переводчика.");
         check(call.consent.containsKey(uid),"Сначала подтвердите передачу звука в звонке.");
         Map peer=this.service.db.get("users",call.peer(uid));
         target=s(this.service.translationSettings(peer),"call_target_language");
         check(List.of("ru","kk","en").contains(target),"Выберите язык перевода в настройках.");
         Map cfg=this.service.ai.config(call.teacher);
         check(s(cfg,"provider").equals("gemini")&&!s(cfg,"key").isBlank(),"У преподавателя не настроен Gemini API.");
         check(!call.tokenPending.contains(uid),"Подключение микрофона уже создаётся.");
         check(now()-call.tokenIssued.getOrDefault(uid,0L)>=60_000,"Повторное подключение микрофона возможно через минуту.");
         call.tokenPending.add(uid);
      }
      try {
         // The provider request must never hold the monitor used by all other calls.
         String token=this.service.ai.liveTranslateToken(call.teacher,target);
         synchronized(this) {
            check(owned(call.id,uid)==call && call.ready(),"Звонок завершён во время подключения.");
            call.tokenIssued.put(uid,now());call.expires=now()+IDLE_TIMEOUT_MS;
         }
         return m("token",token,"targetLanguage",target);
      } finally {call.tokenPending.remove(uid);}
   }

   synchronized Map<String,Object> relay(Map<String,Object> user, Map<String,Object> input) throws Exception {
      Call c=owned(req(input,"call",60),s(user,"id"));
      c.expires=now()+IDLE_TIMEOUT_MS;
      check(c.ready(),"Звонок ещё не принят обоими участниками.");
      check(c.consent.containsKey(s(user,"id")),"Нет согласия на передачу аудио.");
      check(yes(this.service.translationSettings(user),"translate_calls"),"Звонки с переводом отключены в настройках.");
      String audio=s(input,"audio");
      Map receiver=this.service.db.get("users",c.peer(s(user,"id")));
      Map receiverPrefs=this.service.translationSettings(receiver);
      if(!yes(receiverPrefs,"voice_translation")) audio="";
      check(audio.length()<=512000,"Аудиофрагмент слишком большой для передачи.");
      check(audio.isEmpty()||audio.matches("[A-Za-z0-9+/=_-]+"),"Неверный формат аудио.");
      String caption=s(input,"caption");
      if(!yes(receiverPrefs,"show_captions")) caption="";
      if(caption.length()>1000) caption=caption.substring(0,1000);
      if(audio.isEmpty()&&caption.isEmpty()) return m("ok",true);
      String recipient=c.peer(s(user,"id"));
      ArrayDeque<Map<String,Object>> q=c.queues.get(recipient);
      synchronized(q) {
         while(q.size()>=MAX_QUEUE) q.removeFirst();
         q.addLast(m("audio",audio,"caption",caption,"at",now()));
      }
      return m("ok",true);
   }

   synchronized Map<String,Object> poll(Map<String,Object> user, String callId) throws Exception {
      Call c=owned(callId,s(user,"id"));
      c.expires=now()+IDLE_TIMEOUT_MS;
      ArrayList<Map<String,Object>> out=new ArrayList<>();
      ArrayDeque<Map<String,Object>> q=c.queues.get(s(user,"id"));
      synchronized(q){while(!q.isEmpty()&&out.size()<4)out.add(q.removeFirst());}
      return m("call",c.publicFor(s(user,"id")),"items",out);
   }

   synchronized Map<String,Object> stop(Map<String,Object> user, Map<String,Object> input) throws Exception {
      Call c=owned(req(input,"call",60),s(user,"id"));
      this.calls.remove(c.id);
      return m("ok",true);
   }

   synchronized List<Map<String,Object>> visible(Map<String,Object> user) {
      expire(); ArrayList<Map<String,Object>> out=new ArrayList<>();
      for(Call c:calls.values()) if(c.has(s(user,"id"))) {
         try {validParticipants(c.teacher,c.student);out.add(c.publicFor(s(user,"id")));}
         catch(Exception unavailable){calls.remove(c.id);}
      }
      return out;
   }

   synchronized void logout(String userId) { calls.entrySet().removeIf(e -> e.getValue().has(userId)); }
   /* Пояснение RU: Очищает просроченные звонки и связанные временные ресурсы. */
   synchronized void expire() { long t=now(); calls.entrySet().removeIf(e -> e.getValue().expires<t); }

   private void validParticipants(String teacherId,String studentId) throws Exception {
      var teacher=service.user(teacherId);var student=service.user(studentId);
      check(service.managesStudent(teacher,student),"Звонок доступен только участникам действующей учебной группы.");
   }

   private Call owned(String id,String userId) throws Exception {
      Call c=calls.get(id);
      check(c!=null&&c.has(userId)&&c.expires>=now(),"Звонок завершён или недоступен.");
      try {validParticipants(c.teacher,c.student);}
      catch(Exception denied){calls.remove(c.id);throw denied;}
      return c;
   }

   private static final class Call extends Util {
      final String id,chat,teacher,student,initiator;
      final long created;
      volatile long expires;
      final java.util.Set<String> accepted=ConcurrentHashMap.newKeySet();
      final Map<String,Long> consent=new ConcurrentHashMap<>();
      final Map<String,Long> tokenIssued=new ConcurrentHashMap<>();
      final java.util.Set<String> tokenPending=ConcurrentHashMap.newKeySet();
      final Map<String,ArrayDeque<Map<String,Object>>> queues=new HashMap<>();
      Call(String id,String chat,String teacher,String student,String initiator,long created){
         this.id=id;this.chat=chat;this.teacher=teacher;this.student=student;this.initiator=initiator;this.created=created;this.expires=created+IDLE_TIMEOUT_MS;
         this.accepted.add(initiator);this.queues.put(teacher,new ArrayDeque<>());this.queues.put(student,new ArrayDeque<>());
      }
      boolean has(String user){return teacher.equals(user)||student.equals(user);}
      boolean ready(){return accepted.contains(teacher)&&accepted.contains(student)&&consent.containsKey(teacher)&&consent.containsKey(student);}
      String peer(String user){return teacher.equals(user)?student:teacher;}
      Map<String,Object> publicFor(String user){
         return m("id",id,"chat",chat,"incoming",!initiator.equals(user),"ready",ready(),"myAccepted",accepted.contains(user),"peerAccepted",accepted.contains(peer(user)),"myConsented",consent.containsKey(user),"peerConsented",consent.containsKey(peer(user)),"created",created,"initiator",initiator);
      }
   }
}
