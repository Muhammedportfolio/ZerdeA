/*
 * Учебное описание ZerdeAI (RU).
 * Сопоставляет доверенные HTTP(S) origin по схеме, хосту и порту. Нужен нативному мосту WebView, чтобы чужая страница не получила полномочия приложения.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
import java.net.URI;
import java.util.Locale;

/** Pure origin validation, shared by the native bridge and headless regression tests. */
final class TrustedOrigin {
   private TrustedOrigin() {}
   static boolean allowed(String address){
      try{URI uri=URI.create(address);String scheme=uri.getScheme();return uri.isAbsolute()&&("http".equalsIgnoreCase(scheme)||"https".equalsIgnoreCase(scheme))&&uri.getHost()!=null&&!uri.getHost().isBlank()&&uri.getRawUserInfo()==null&&uri.getPort()>=-1&&uri.getPort()<=65535;}catch(Exception ignored){return false;}
   }
   static boolean same(String expected,String actual){
      if(!allowed(expected)||!allowed(actual))return false;
      URI a=URI.create(expected),b=URI.create(actual);
      return a.getScheme().equalsIgnoreCase(b.getScheme())&&a.getHost().equalsIgnoreCase(b.getHost())&&port(a)==port(b);
   }
   private static int port(URI uri){return uri.getPort()!=-1?uri.getPort():"https".equals(uri.getScheme().toLowerCase(Locale.ROOT))?443:80;}
}
