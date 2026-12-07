/*
 * Учебное описание ZerdeAI (RU).
 * Исполняет учебные программы Java, Python и C++ в отдельных контейнерах Docker. Ограничивает сеть, ресурсы и время. Автотесты сравнивают фактический вывод одной задачи с её ожидаемыми результатами.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

class Runner extends Util {
   private static final java.util.concurrent.Semaphore EXECUTION_SLOTS=new java.util.concurrent.Semaphore(2,true);
   private static final Set<String> ACTIVE_CONTAINERS = ConcurrentHashMap.newKeySet();
   private static final Map<String, String> IMAGES = Map.of(
      "Java", "eclipse-temurin:17-jdk", "Python", "python:3.12-slim", "C++", "gcc:14");

   static {
      Runtime.getRuntime().addShutdownHook(new Thread(() -> {
         for (String name : List.copyOf(ACTIVE_CONTAINERS)) stopContainer(name);
      }, "zerde-compiler-stop"));
   }

   /* Пояснение RU: Останавливает контейнер, имя которого зарегистрировало приложение. Не завершает произвольные процессы Java. */
   private static void stopContainer(String name) {
      ACTIVE_CONTAINERS.remove(name);
      try { process(List.of("docker", "rm", "-f", name), "", 5); } catch (Exception ignored) { }
   }

   /* Пояснение RU: Проверяет наличие Docker CLI, доступность движка и языковых образов. Не запускает решение студента. */
   static Map<String, Object> status() throws Exception {
      Proc version;
      try { version = process(List.of("docker", "--version"), "", 5); }
      catch (IllegalArgumentException missing) { return m("ready", false, "reason", "cli", "message", missing.getMessage()); }
      if (version.exit != 0) return m("ready", false, "reason", "cli", "message", "Docker Desktop не найден. Установите Docker Desktop и перезапустите Zerde AI.");
      Proc server = process(List.of("docker", "info", "--format", "{{.ServerVersion}}"), "", 6);
      if (server.exit != 0) return m("ready", false, "reason", "daemon", "message", "Docker установлен, но движок не запущен. Откройте Docker Desktop, дождитесь статуса «Работает» и повторите проверку.");
      ArrayList<String> missing = new ArrayList<>();
      for (String image : IMAGES.values()) {
         Proc inspected = process(List.of("docker", "image", "inspect", image), "", 8);
         if (inspected.exit != 0) missing.add(image);
      }
      return m("ready", true, "reason", missing.isEmpty() ? "ready" : "images", "message", missing.isEmpty() ? "Docker готов к безопасному запуску кода." : "Docker работает. Для выбранных языков нужно загрузить образы: " + String.join(", ", missing), "missingImages", missing, "serverVersion", server.out.strip());
   }

   /* Пояснение RU: Ограничивает параллельность пробных запусков и передаёт код в изолированный контейнер. */
   static Map<String, Object> runSnippet(String language, String code, String input) throws Exception {
      check(EXECUTION_SLOTS.tryAcquire(),"Компилятор занят. Дождитесь завершения текущих запусков.");
      try { return runSnippetIsolated(language,code,input); }
      finally { EXECUTION_SLOTS.release(); }
   }

   private static Map<String,Object> runSnippetIsolated(String language,String code,String input) throws Exception {
      check(List.of("Java", "Python", "C++").contains(language), "Выберите язык Java, Python или C++");
      check(code != null && !code.isBlank() && code.length() <= 30000, "Введите код (до 30000 символов)");
      check(input != null && input.length() <= 10000, "Ввод слишком длинный (максимум 10000 символов)");
      String image = switch (language) {
         case "Python" -> "python:3.12-slim";
         case "C++" -> "gcc:14";
         default -> "eclipse-temurin:17-jdk";
      };
      Proc inspected = process(List.of("docker", "image", "inspect", image), "", 10);
      if (inspected.exit != 0) {
         Proc server = process(List.of("docker", "info", "--format", "{{.ServerVersion}}"), "", 6);
         if (server.exit != 0) throw new IllegalArgumentException("Docker установлен, но движок не запущен. Запустите Docker Desktop в режиме Linux containers и повторите запуск.");
         throw new IllegalArgumentException("Не найден образ для выбранного языка. Выполните в терминале:\ndocker pull " + image);
      }
      Path source = Files.createTempDirectory("zerde-code-");
      String filename = switch (language) { case "Python" -> "main.py"; case "C++" -> "main.cpp"; default -> "Main.java"; };
      try {
         Files.writeString(source.resolve(filename), code, StandardCharsets.UTF_8);
         try {
            Files.setPosixFilePermissions(source, PosixFilePermissions.fromString("rwxr-xr-x"));
            Files.setPosixFilePermissions(source.resolve(filename), PosixFilePermissions.fromString("rw-r--r--"));
         } catch (UnsupportedOperationException ignored) { }
         String name = "zerde-run-" + UUID.randomUUID();
         ArrayList<String> command = new ArrayList<>(List.of(
            "docker", "run", "--pull=never", "--rm", "-i", "--name", name,
            "--network=none", "--memory=256m", "--cpus=1", "--pids-limit=64", "--cap-drop=ALL",
            "--security-opt=no-new-privileges", "--read-only", "--user=65534:65534",
            "--tmpfs", "/work:rw,exec,size=32m,mode=1777", "--tmpfs", "/tmp:rw,size=32m,mode=1777",
            "--mount", "type=bind,src=" + source.toAbsolutePath() + ",dst=/source,readonly", image));
         if (language.equals("Python")) command.addAll(List.of("python", "-B", "/source/main.py"));
         else if (language.equals("C++")) command.addAll(List.of("sh", "-c", "g++ -std=c++17 -O0 /source/main.cpp -o /work/main && exec /work/main"));
         else command.addAll(List.of("java", "-Xmx96m", "/source/Main.java"));
         Proc result;
         ACTIVE_CONTAINERS.add(name);
         try { result = process(command, input, 15); }
         finally { stopContainer(name); }
         return m("language", language, "exitCode", result.exit, "output", result.out,
            "error", result.err, "timedOut", result.exit == -1);
      } finally {
         try (Stream<Path> paths = Files.walk(source)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
         }
      }
   }

   /* Пояснение RU: Ограничивает параллельность официальных запусков и запускает тесты конкретной задачи. */
   static Map<String, Object> run(Map<String, Object> var0, String var1) throws Exception {
      check(EXECUTION_SLOTS.tryAcquire(),"Компилятор занят. Дождитесь завершения текущих запусков.");
      try { return runAssessedIsolated(var0,var1); }
      finally { EXECUTION_SLOTS.release(); }
   }

   /* Пояснение RU: Проверяет язык, размер программы и набор тестов, выполняет каждый вход и сохраняет фактический вывод/ошибку. */
   private static Map<String,Object> runAssessedIsolated(Map<String,Object> var0,String var1) throws Exception {
      check(List.of("Java","Python","C++").contains(s(var0,"language")),"Неподдерживаемый язык программирования");
      check(!list(var0,"tests").isEmpty() && list(var0,"tests").size()<=20,"Нужно от 1 до 20 автотестов");
      for(Object test:list(var0,"tests")) {
         check(s(obj(test),"input").length()<=10000 && s(obj(test),"expected").length()<=10000,"Контрольный пример слишком большой");
      }
      check(!var1.isBlank() && var1.length() <= 30000, "Введите код (до 30000 символов)");
      String var2 = s(var0, "language");

      String var3 = switch (var2) {
         case "Python" -> "python:3.12-slim";
         case "C++" -> "gcc:14";
         default -> "eclipse-temurin:17-jdk";
      };
      Runner.Proc var4 = process(List.of("docker", "image", "inspect", var3), "", 10);
      if (var4.exit != 0) {
         Runner.Proc server = process(List.of("docker", "info", "--format", "{{.ServerVersion}}"), "", 6);
         if (server.exit != 0) throw new IllegalArgumentException("Docker установлен, но движок не запущен. Запустите Docker Desktop в режиме Linux containers и повторите запуск.");
         throw new IllegalArgumentException("Не найден образ для выбранного языка. Выполните в терминале:\ndocker pull " + var3);
      } else {
         Path var44 = Files.createTempDirectory("edutest-code-");
         ArrayList var6 = new ArrayList();
         int var7 = 0;

         Map var46;
         try {
            String var8 = switch (var2) {
               case "Python" -> "main.py";
               case "C++" -> "main.cpp";
               default -> "Main.java";
            };
            Files.writeString(var44.resolve(var8), var1);

            try {
               Files.setPosixFilePermissions(var44, PosixFilePermissions.fromString("rwxr-xr-x"));
               Files.setPosixFilePermissions(var44.resolve(var8), PosixFilePermissions.fromString("rw-r--r--"));
            } catch (UnsupportedOperationException var41) {
            }

            List var9 = arr(var0.get("tests"));

            for (int var45 = 0; var45 < var9.size(); var45++) {
               Map var11 = obj(var9.get(var45));
               String var12 = "edutest-" + UUID.randomUUID();
               ArrayList var13 = new ArrayList<>(
                  List.of(
                     "docker",
                     "run",
                     "--pull=never",
                     "--rm",
                     "-i",
                     "--name",
                     var12,
                     "--network=none",
                     "--memory=256m",
                     "--cpus=1",
                     "--pids-limit=64",
                     "--cap-drop=ALL",
                     "--security-opt=no-new-privileges",
                     "--read-only",
                     "--user=65534:65534",
                     "--tmpfs",
                     "/work:rw,exec,size=32m,mode=1777",
                     "--tmpfs",
                     "/tmp:rw,size=32m,mode=1777",
                     "--mount",
                     "type=bind,src=" + var44.toAbsolutePath() + ",dst=/source,readonly",
                     var3
                  )
               );
               if (var2.equals("Python")) {
                  var13.addAll(List.of("python", "-B", "/source/main.py"));
               } else if (var2.equals("C++")) {
                  var13.addAll(List.of("sh", "-c", "g++ -std=c++17 -O0 /source/main.cpp -o /work/main && exec /work/main"));
               } else {
                  var13.addAll(List.of("java", "-Xmx96m", "/source/Main.java"));
               }

               Runner.Proc var14;
               ACTIVE_CONTAINERS.add(var12);
               try {
                  var14 = process(var13, s(var11, "input"), 15);
               } finally {
                  stopContainer(var12);
               }

               boolean var15 = var14.exit == 0 && normalizeOutput(var14.out).equals(normalizeOutput(s(var11, "expected")));
               if (var15) {
                  var7++;
               }

               var6.add(
                  m(
                     "title",
                     "Контрольный пример " + (var45 + 1),
                     "ok",
                     var15,
                     "text",
                     "Выполнение " + var2,
                     "answer",
                     var14.out,
                     "expected",
                     s(var11, "expected"),
                     "explanation",
                     var14.exit == -1
                        ? "Превышен лимит времени или вывода."
                        : (
                           var14.exit == 0
                              ? (var15 ? "Результат совпадает." : "Результат не совпадает.")
                              : "Ошибка выполнения/компиляции (код " + var14.exit + "):\n" + var14.err
                        )
                  )
               );
            }

            var46 = m("score", var7, "total", var9.size(), "details", var6);
         } finally {
            try (Stream<Path> var19 = Files.walk(var44)) {
               for (Path var21 : var19.sorted(Comparator.reverseOrder()).toList()) {
                  Files.deleteIfExists(var21);
               }
            }
         }

         return var46;
      }
   }

   /* Пояснение RU: Нормализует вывод перед точным сравнением. Логически похожие тексты ошибок не становятся автоматически одинаковыми. */
   static String normalizeOutput(String var0) {
      return var0.replace("\r\n", "\n").strip();
   }

   /* Пояснение RU: Управляет внешним процессом, вводом, выводом и временем ожидания. Используется для команд Docker. */
   static Runner.Proc process(List<String> var0, String var1, int var2) throws Exception {
      Process var3;
      try {
         var3 = new ProcessBuilder(var0).start();
      } catch (IOException var19) {
         if (!var0.isEmpty() && var0.get(0).equalsIgnoreCase("docker"))
            throw new IllegalArgumentException("Docker CLI не найден. Установите Docker Desktop, запустите его с Linux containers и перезапустите Zerde AI.");
         throw new IllegalArgumentException("Не удалось запустить команду компилятора: " + var19.getMessage());
      }

      ByteArrayOutputStream var4 = new ByteArrayOutputStream();
      ByteArrayOutputStream var5 = new ByteArrayOutputStream();
      AtomicBoolean var6 = new AtomicBoolean();
      Thread var7 = drain(var3, var3.getInputStream(), var4, var6);
      Thread var8 = drain(var3, var3.getErrorStream(), var5, var6);

      Runner.Proc var10;
      try {
         try (OutputStream var9 = var3.getOutputStream()) {
            var9.write(var1.getBytes(StandardCharsets.UTF_8));
         } catch (IOException var21) {
         }

         boolean var23 = var3.waitFor(var2, TimeUnit.SECONDS);
         if (!var23) {
            var3.destroyForcibly();
         }

         var3.waitFor(3L, TimeUnit.SECONDS);
         var7.join(1500L);
         var8.join(1500L);
         var10 = new Runner.Proc(var23 && !var6.get() ? var3.exitValue() : -1, var4.toString(StandardCharsets.UTF_8), var5.toString(StandardCharsets.UTF_8));
      } finally {
         if (var3.isAlive()) {
            var3.destroyForcibly();
         }
      }

      return var10;
   }

   static Thread drain(Process var0, InputStream var1, ByteArrayOutputStream var2, AtomicBoolean var3) {
      Thread var4 = new Thread(() -> {
         try {
            InputStream var4x = var1;

            try {
               byte[] var5 = new byte[2048];

               int var6;
               while ((var6 = var1.read(var5)) != -1) {
                  if (var2.size() + var6 > 65536) {
                     var3.set(true);
                     var0.destroyForcibly();
                     break;
                  }

                  var2.write(var5, 0, var6);
               }
            } catch (Throwable var8) {
               if (var1 != null) {
                  try {
                     var4x.close();
                  } catch (Throwable var7) {
                     var8.addSuppressed(var7);
                  }
               }

               throw var8;
            }

            if (var1 != null) {
               var1.close();
            }
         } catch (IOException var9) {
         }
      });
      var4.setDaemon(true);
      var4.start();
      return var4;
   }

   record Proc(int exit, String out, String err) {
   }
}
