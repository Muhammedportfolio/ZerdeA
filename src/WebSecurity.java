/*
 * Учебное описание ZerdeAI (RU).
 * Ограничивает операции управления сервером прямым локальным доступом. Проверяет loopback, Host и признаки проксирования; роль преподавателя сама по себе не заменяет эти проверки.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
import com.sun.net.httpserver.HttpExchange;
import java.util.List;

/** Checks for operations which control the trusted server, rather than a teaching group. */
final class WebSecurity {
   private WebSecurity() { }

   /* Пояснение RU: Проверяет loopback, Host и отсутствие проксирующих заголовков. */
   static boolean directLocal(HttpExchange exchange) {
      if (!exchange.getRemoteAddress().getAddress().isLoopbackAddress()) return false;
      for (String name : List.of("Forwarded", "X-Forwarded-For", "X-Forwarded-Host", "X-Forwarded-Proto", "CF-Connecting-IP"))
         if (exchange.getRequestHeaders().containsKey(name)) return false;
      String host=exchange.getRequestHeaders().getFirst("Host");
      int port=exchange.getLocalAddress().getPort();
      return host!=null && List.of("localhost:"+port,"127.0.0.1:"+port,"[::1]:"+port).contains(host.toLowerCase(java.util.Locale.ROOT));
   }

   static void requireLocal(HttpExchange exchange) {
      if (!directLocal(exchange)) throw new SecurityException("Эта операция доступна только непосредственно на компьютере сервера через localhost.");
   }

   /* Пояснение RU: Разрешает полную копию сервера только локальному владельцу teacher-main. */
   static void requireServerOwner(HttpExchange exchange, java.util.Map<String,Object> user) {
      requireLocal(exchange);
      if (!"teacher".equals(Util.s(user,"role")) || !"teacher-main".equals(Util.s(user,"id")))
         throw new SecurityException("Полная резервная копия доступна только владельцу сервера на этом компьютере.");
   }
}
