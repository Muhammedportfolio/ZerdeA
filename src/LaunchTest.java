/*
 * Учебное описание ZerdeAI (RU).
 * Регрессионные тесты. Проверки логики запуска и выбора адреса/порта. Тестовый main запускается сценариями scripts/test.ps1 и scripts/test.py.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
public class LaunchTest {
 public static void main(String[] args)throws Exception {
  try(ServerSocket reserved=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1"))) {
   int p=reserved.getLocalPort();
   if(SafeLaunch.available(p))throw new AssertionError("occupied");
   if(SafeLaunch.selectPort(p)==p)throw new AssertionError("collision fallback");
  }
  HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  AtomicReference<String> html=new AtomicReference<>("<title>Zerde AI</title><script src='/app.js'></script>");
  server.createContext("/",e->{byte[] b=html.get().getBytes(StandardCharsets.UTF_8);e.sendResponseHeaders(200,b.length);e.getResponseBody().write(b);e.close();});server.start();
  try {
   int p=server.getAddress().getPort();if(SafeLaunch.selectPort(p)!=-p)throw new AssertionError("legacy reconnect");
   html.set("<meta name=\"application-name\" content=\"ZerdeAI\"><title>Learning workspace</title><script src='/app.js'></script>");
   if(SafeLaunch.selectPort(p)!=-p)throw new AssertionError("modern product marker reconnect");
   html.set("<title>Other service</title><script src='/app.js'></script>");
   if(SafeLaunch.isZerde(p))throw new AssertionError("unrelated service was accepted");
  }finally{server.stop(0);}
  try(ServerSocket s=new ServerSocket(0)){int p=s.getLocalPort();s.close();if(SafeLaunch.selectPort(p)!=p)throw new AssertionError("fresh launch");}
  System.out.println("PASS: fresh launch, occupied-port fallback, legacy reconnect, product-marker reconnect, unrelated-service rejection");
 }
}
