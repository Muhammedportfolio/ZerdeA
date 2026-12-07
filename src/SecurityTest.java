/*
 * Учебное описание ZerdeAI (RU).
 * Регрессионные тесты. Проверки ролей, локальных административных операций и изоляции учебных данных. Тестовый main запускается сценариями scripts/test.ps1 и scripts/test.py.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

/** Real service and HTTP regression checks. All databases are forced to temporary H2. */
class SecurityTest extends Util {
   static int count;
   interface Operation { void run() throws Exception; }
   static void ok(boolean condition,String message) { if(!condition)throw new AssertionError(message);count++;System.out.println("PASS "+message); }
   static void rejects(Operation op,String message)throws Exception {
      try{op.run();throw new AssertionError(message+" accepted");}catch(IllegalArgumentException|SecurityException expected){ok(true,message);}
   }
   static Map<String,Object> teacher(String id,String password)throws Exception {
      String salt=salt();return m("id",id,"login",id,"name","Test teacher","role","teacher","active",true,"group","","salt",salt,"hash",hash(password,salt));
   }
   static Map<String,Object> task(){return m("title","Access check","subject","Programming","topic","Conditions","language","Java","contentLanguage","en","type","quiz","published",true,"settings",m("minutes",15,"attempts",2,"deadline",0,"shuffle",false,"reveal","immediate","groups",List.of(),"students",List.of()),"body",m("questions",List.of(m("text","2 + 2?","options",List.of("4","3","5","6"),"correct",0,"points",1,"explanation","Addition."))));}
   static HttpClient client(){return HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL)).build();}
   static HttpResponse<String> request(HttpClient client,String base,String path,String method,Map<String,Object> body,String csrf,String... headers)throws Exception{
      var b=HttpRequest.newBuilder(URI.create(base+path));
      for(int i=0;i<headers.length;i+=2)b.header(headers[i],headers[i+1]);
      if(!csrf.isEmpty())b.header("X-CSRF",csrf);
      if(body!=null)b.header("Content-Type","application/json");
      b.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(Json.write(body)));
      return client.send(b.build(),HttpResponse.BodyHandlers.ofString());
   }
   static String login(HttpClient c,String base,String name,String password)throws Exception {
      var result=request(c,base,"/api/login","POST",m("role","teacher","login",name,"password",password),"");
      ok(result.statusCode()==200,"test teacher authenticates");return s(obj(Json.parse(result.body())),"csrf");
   }
   public static void main(String[] args)throws Exception {
      rejects(()->Json.parse("{\"grade\":1e309}"),"non-finite JSON numbers cannot poison saved records");
      rejects(()->Json.parse("{\"id\":\"first\",\"id\":\"second\"}"),"ambiguous duplicate JSON fields are rejected");
      rejects(()->Json.parse("{\"grade\":+4}"),"nonstandard signed JSON numbers are rejected");
      rejects(()->Json.parse("[".repeat(100)+"0"+"]".repeat(100)),"excessively nested JSON is rejected without stack overflow");
      rejects(()->Json.write(m("grade",Double.NaN)),"non-finite generated values cannot be serialized as invalid JSON");
      var home=Files.createTempDirectory("zerde-security-");
      try(var db=new Database(home,true)){
         var svc=new Service(db);var a=db.get("users","teacher-main");var b=teacher("teacher-b","teacher-b-secret");db.put("users",b);
         ok(Files.exists(home.resolve("FIRST_LOGIN.txt")),"fresh installation creates a private unique first-login credential");
         try(var second=new Database(Files.createTempDirectory("zerde-other-bootstrap-"),true)){
            new Service(second);ok(!s(a,"hash").equals(s(second.get("users","teacher-main"),"hash")),"fresh installations never share a built-in password hash");
         }
         var ga=obj(svc.groups(a,m("name","Group A")));var gb=obj(svc.groups(b,m("name","Group B")));
         var sa=svc.usersSave(a,m("login","StudentA","name","Test Student A","password","student-a-pass","group",ga.get("id")));
         var sb=svc.usersSave(b,m("login","StudentB","name","Test Student B","password","student-b-pass","group",gb.get("id")));
         var unassigned=svc.usersSave(b,m("login","PendingB","name","Pending B","password","pending-b-pass","group",""));
         ok(list(svc.state(a),"users").size()==1,"teacher sees only own students, including no foreign unassigned accounts");
         ok(list(svc.state(b),"users").size()==2,"creator can manage own unassigned student");
         rejects(()->svc.usersSave(a,m("id",sb.get("id"),"login","StudentB","name","Hijacked","password","hijacked-pass","group",ga.get("id"))),"teacher cannot reset or transfer another teacher's student");
         ok(s(db.get("users",s(sb,"id")),"name").equals("Test Student B"),"rejected account edit leaves persisted data intact");
         rejects(()->svc.usersSave(a,m("id",unassigned.get("id"),"login","PendingB","name","Hijacked","password","hijacked-pass","group","")),"unassigned account ownership cannot be bypassed");
         var openTask=svc.saveTask(a,task());
         ok(svc.available(sa,openTask)&&!svc.available(sb,openTask),"unrestricted task audience is still limited to the teacher's groups");
         ok(list(svc.state(sb),"tasks").isEmpty(),"student catalog never includes another teacher's unrestricted task");
         var targeted=task();obj(targeted.get("settings")).put("students",List.of(sb.get("id")));
         rejects(()->svc.saveTask(a,targeted),"teacher cannot target a student outside permitted groups");
         ok(s(openTask,"contentLanguage").equals("en"),"English assignment content is accepted by the server");
         var started=svc.start(sa,m("id",openTask.get("id")));
         svc.submit(sa,m("id",started.get("id"),"revision",started.get("revision"),"answers",List.of(0)));
         var chat=svc.chatOpen(a,m("student",sa.get("id")));
         svc.ai.configure(s(a,"id"),m("provider","gemini","model","test-model","key","test-only-placeholder"));
         var calls=new VoiceCalls(svc);var call=calls.start(a,m("chat",chat.get("id")));
         ok(!s(call,"id").isBlank(),"call coordination accepts a current teacher-student relationship without contacting a provider");
         var moved=db.get("users",s(sa,"id"));moved.put("group",gb.get("id"));db.put("users",moved);
         ok(list(svc.state(a),"results").isEmpty(),"former teacher cannot list historical attempts after group transfer");
         rejects(()->svc.getAttempt(a,s(started,"id")),"former teacher cannot request a transferred student's attempt by ID");
         ok(!svc.getAttempt(moved,s(started,"id")).isEmpty(),"student retains access to own historical attempts after transfer");
         rejects(()->calls.poll(a,s(call,"id")),"group transfer revokes an in-progress call before any further audio is relayed");
         rejects(()->calls.start(a,m("chat",chat.get("id"))),"historical chat membership cannot authorize a new call outside current groups");
         moved.put("group",ga.get("id"));db.put("users",moved);
         String beforeHash=s(db.get("users",s(sa,"id")),"hash");
         var admin=teacher("root","local-admin-pass");db.put("zerde-admin",admin);db.put("extensionData",m("id","retained","payload","keep"));
         var backup=db.backup();db.restore(backup);
         ok(db.all("zerde-admin").size()==1&&db.all("extensionData").size()==1,"domain restore preserves local admin and unrelated extension records");
         ok(beforeHash.equals(s(db.get("users",s(sa,"id")),"hash")),"backup restore preserves existing password hashes");
         var invalid=copy(backup);invalid.put("learningPlans",List.of(m("id","broken","owner",a.get("id"),"student","missing","days",7,"steps",List.of())));
         rejects(()->db.restore(invalid),"invalid plan references are rejected before restore begins");
         ok(db.all("users").size()==5,"failed restore leaves all five user accounts intact");
      }
      var server=new Server(Files.createTempDirectory("zerde-security-http-"),"127.0.0.1",0,true);
      try{
         var owner=server.db.get("users","teacher-main");String secret="owner-test-"+id(),salt=salt();owner.put("salt",salt);owner.put("hash",hash(secret,salt));server.db.put("users",owner);
         var other=teacher("teacher-http","http-test-secret");server.db.put("users",other);
         String base="http://127.0.0.1:"+server.http.getAddress().getPort();var a=client();var second=client();var b=client();
         String csrf=login(a,base,s(owner,"login"),secret);login(second,base,s(owner,"login"),secret);String otherCsrf=login(b,base,s(other,"login"),"http-test-secret");
         ok(request(a,base,"/api/backup","GET",null,"").statusCode()==200,"local server owner can download a complete backup");
         ok(request(b,base,"/api/backup","GET",null,"").statusCode()==403,"group teacher cannot download global account data");
         ok(request(a,base,"/api/backup","GET",null,"","X-Forwarded-For","203.0.113.8").statusCode()==403,"forwarded localhost requests cannot download global backup");
         ok(request(a,base,"/api/google/start","POST",m(),csrf,"Forwarded","for=203.0.113.8").statusCode()==403,"proxy-origin Google setup is blocked before provider access");
         ok(request(a,base,"/api/state","PUT",null,"").statusCode()==405,"unexpected HTTP verbs are rejected");
         var html=request(a,base,"/","GET",null,"");
         ok(!html.body().contains("<script>")&&html.body().contains("/theme.js"),"theme bootstrap is served without an inline-script CSP violation");
         ok(html.headers().firstValue("content-security-policy").orElse("").contains("object-src 'none'"),"active embedded objects are blocked by CSP");
         String updated="updated-"+id();
         ok(request(a,base,"/api/profile","POST",m("oldPassword",secret,"newPassword",updated),csrf).statusCode()==200,"authenticated password change succeeds");
         ok(request(second,base,"/api/state","GET",null,"").statusCode()==401,"password change revokes other active sessions");
         ok(request(a,base,"/api/state","GET",null,"").statusCode()==200,"password change preserves current verified session");
         ok(request(b,base,"/api/restore","POST",m("password","http-test-secret","backup",server.db.backup()),otherCsrf).statusCode()==403,"group teacher cannot restore or replace the whole server database");
         server.svc.ai.configure("teacher-main",m("provider","gemini","model","test-model","key","test-only-placeholder"));
         var snapshot=server.db.backup();
         ok(request(a,base,"/api/restore","POST",m("password",updated,"backup",snapshot),csrf).statusCode()==200,"server owner can restore a validated local snapshot");
         ok(s(server.svc.ai.config("teacher-main"),"key").equals("test-only-placeholder"),"restore preserves encrypted AI settings for retained teachers");
      }finally{server.stop();}
      System.out.println("TOTAL "+count+" security checks passed");
   }
}
