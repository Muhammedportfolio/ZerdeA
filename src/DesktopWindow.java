/*
 * Учебное описание ZerdeAI (RU).
 * Нативное окно JavaFX с WebView. Запускает локальный Server либо подключается к заданному адресу. Bridge связывает доверенную веб-страницу с возможностями Windows, включая файлы и звук.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
import java.awt.Desktop;
import java.io.File;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Worker.State;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.image.Image;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.BorderPane;
import javafx.scene.web.WebView;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import netscape.javascript.JSObject;

public class DesktopWindow extends Application {
   DesktopWindow.Bridge bridge;
   Server local;
   Tunnel tunnel;
   WebView webView;
   private String trustedUrl;

   /* Пояснение RU: Перед доступом к нативным возможностям сравнивает текущую страницу с доверенным origin. */
   boolean isTrusted(){return this.webView!=null&&TrustedOrigin.same(this.trustedUrl,this.webView.getEngine().getLocation());}

   /* Пояснение RU: Создаёт локальный сервер или использует edutest.url и открывает доверенную страницу в JavaFX WebView. */
   public void start(Stage var1) {
      String var2 = System.getProperty("edutest.url", "");
      if (var2.isBlank()) {
         int var3 = Integer.getInteger("edutest.port", 8080);
         var2 = "http://localhost:" + var3;

         try {
            this.local = new Server(
               Path.of(System.getProperty("edutest.home", Path.of(System.getProperty("user.home"), "EduTestSuite2").toString())),
               System.getProperty("edutest.host", "127.0.0.1"),
               var3
            );
         } catch (Exception var7) {
            new Alert(
                  AlertType.ERROR,
                  "Не удалось запустить сервер: " + var7.getMessage() + "\nЗакройте другой экземпляр или подключитесь через CONNECT.bat.",
                  new ButtonType[0]
               )
               .showAndWait();
            Platform.exit();
            return;
         }
      }

      if(!TrustedOrigin.allowed(var2)){
         new Alert(AlertType.ERROR,"Адрес сервера должен быть HTTP/HTTPS без встроенных учётных данных.",new ButtonType[0]).showAndWait();
         try{if(this.local!=null)this.local.stop();}catch(Exception ignored){}
         Platform.exit();return;
      }
      this.trustedUrl=var2;
      var1.getIcons().add(new Image(DesktopWindow.class.getResourceAsStream("/assets/icon.png")));
      WebView var8 = new WebView();
      this.webView = var8;
      var8.getEngine().setJavaScriptEnabled(true);
      var8.getEngine().setConfirmHandler(var0 -> {
         Alert var1x = new Alert(AlertType.CONFIRMATION, var0, new ButtonType[]{ButtonType.YES, ButtonType.NO});
         return var1x.showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
      });
      var8.getEngine().setOnAlert(var0 -> new Alert(AlertType.INFORMATION, (String)var0.getData(), new ButtonType[0]).showAndWait());
      var8.getEngine().setCreatePopupHandler(var0 -> {
         WebView var1x = new WebView();
         Stage var2x = new Stage();
         var2x.setTitle("Zerde AI");
         var2x.setScene(new Scene(var1x, 900.0, 700.0));
         var2x.show();
         return var1x.getEngine();
      });
      BorderPane var4 = new BorderPane(var8);
      if (this.local != null) {
         try {
            Path var5 = Path.of(DesktopWindow.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            if (!Files.isDirectory(var5)) {
               var5 = var5.getParent();
            }

            this.tunnel = new Tunnel(Tunnel.command(var5, this.local.http.getAddress().getPort()), var0 -> {});
            Runtime.getRuntime().addShutdownHook(new Thread(() -> this.tunnel.close(), "zerde-tunnel-stop"));
            this.tunnel.start();
         } catch (Exception var6) {
            System.err.println("Tunnel initialization failed: " + var6.getMessage());
         }
      }

      var1.setTitle("Zerde AI");
      var1.setScene(new Scene(var4, 1240.0, 840.0));
      var1.setOnCloseRequest(var0 -> Platform.exit());
      var1.setMinWidth(860.0);
      var1.setMinHeight(620.0);
      var1.show();
      this.bridge = new DesktopWindow.Bridge(var1, this);
      var8.getEngine().getLoadWorker().stateProperty().addListener((var2x, var3x, var4x) -> {
         if(var4x==State.SCHEDULED||var4x==State.RUNNING){
            this.bridge.stopMicrophone();this.bridge.stopAudio();
            try{((JSObject)var8.getEngine().executeScript("window")).removeMember("nativeBridge");}catch(Exception ignored){}
         }
         if(var4x==State.SUCCEEDED){
            JSObject window=(JSObject)var8.getEngine().executeScript("window");
            if(this.isTrusted()){
               window.setMember("nativeBridge",this.bridge);
               var8.getEngine().executeScript("if(window.nativeOnlineReady)window.nativeOnlineReady()");
            }else window.removeMember("nativeBridge");
         }
      });
      var8.getEngine().locationProperty().addListener((observable,oldLocation,newLocation)->{
         if(!TrustedOrigin.same(this.trustedUrl,newLocation)){this.bridge.stopMicrophone();this.bridge.stopAudio();}
      });
      var8.getEngine().load(var2);
   }

   public void stop() {
      if (this.bridge != null) {
         this.bridge.stopMicrophone();
         this.bridge.stopAudio();
      }
      if (this.tunnel != null) {
         this.tunnel.close();
      }

      if (this.local != null) {
         try {
            this.local.stop();
         } catch (Exception var2) {
         }
      }

      System.exit(0);
   }

   public static void main(String[] var0) {
      launch(var0);
   }

   public static class Bridge {
      final Stage stage;
      final DesktopWindow owner;
      private volatile TargetDataLine microphone;
      private volatile String microphoneError = "";
      private volatile SourceDataLine speaker;
      private final BlockingQueue<byte[]> speakerQueue = new ArrayBlockingQueue<>(6);
      private volatile boolean speakerWorkerRunning;
      private volatile Thread speakerWorker;
      private volatile String speakerError = "";

      Bridge(Stage var1, DesktopWindow var2) {
         this.stage = var1;
         this.owner = var2;
      }

      private boolean trusted(){return this.owner!=null&&this.owner.isTrusted();}

      public boolean hasOnlineSite() {
         return this.trusted()&&this.owner.local != null;
      }

      public boolean startDockerDesktop() throws Exception {
         if(!this.trusted())throw new IllegalStateException("Недоверенный источник страницы.");
         String local = System.getenv("LOCALAPPDATA");
         String programFiles = System.getenv("ProgramFiles");
         Path executable = local == null ? Path.of(System.getProperty("user.home"), "AppData", "Local", "Programs", "DockerDesktop", "Docker Desktop.exe") : Path.of(local, "Programs", "DockerDesktop", "Docker Desktop.exe");
         if (!Files.isRegularFile(executable) && programFiles != null) executable = Path.of(programFiles, "Docker", "Docker", "Docker Desktop.exe");
         if (!Files.isRegularFile(executable)) throw new IllegalStateException("Docker Desktop не найден. Запустите его из меню Пуск.");
         new ProcessBuilder(executable.toString()).start();
         return true;
      }

      public String onlineState() {
         if(!this.trusted())return "ERROR";
         return this.owner.tunnel == null ? "ERROR" : this.owner.tunnel.snapshot().state().name();
      }

      public String onlineUrl() {
         if(!this.trusted())return "";
         return this.owner.tunnel == null ? "" : this.owner.tunnel.snapshot().url();
      }

      public String onlineMessage() {
         if(!this.trusted())return "";
         return this.owner.tunnel == null ? "Не удалось подготовить туннель." : this.owner.tunnel.snapshot().message();
      }

      public void retryOnline() {
         if(!this.trusted())return;
         if (this.owner.tunnel != null) {
            this.owner.tunnel.start();
         }
      }

      public void copyOnline() {
         if(!this.trusted())return;
         if (this.owner.tunnel != null) {
            Tunnel.View var1 = this.owner.tunnel.snapshot();
            if (var1.state() == Tunnel.State.READY) {
               ClipboardContent var2 = new ClipboardContent();
               var2.putString(var1.url());
               Clipboard.getSystemClipboard().setContent(var2);
            }
         }
      }

      public void openOnline() {
         if(!this.trusted())return;
         if (this.owner.tunnel == null) return;
         String url = this.owner.tunnel.snapshot().url();
         if (!Tunnel.ADDRESS.matcher(url).matches()) return;
         try {
            Desktop.getDesktop().browse(URI.create(url));
         } catch (Exception error) {
            Platform.runLater(() -> new Alert(AlertType.INFORMATION, "Откройте в Chrome или Edge: " + url, new ButtonType[0]).showAndWait());
         }
      }

      public String microphoneDevices() {
         if(!this.trusted())return "[]";
         java.util.ArrayList<java.util.Map<String,Object>> devices = new java.util.ArrayList<>();
         devices.add(Util.m("id", "default", "label", "Устройство по умолчанию"));
         Mixer.Info[] mixers = AudioSystem.getMixerInfo();
         for (int i = 0; i < mixers.length; i++) {
            try {
               if (AudioSystem.getMixer(mixers[i]).getTargetLineInfo().length > 0) {
                  devices.add(Util.m("id", String.valueOf(i), "label", mixers[i].getName()));
               }
            } catch (Exception ignored) {}
         }
         return Json.write(devices);
      }

      public synchronized boolean startMicrophone(String deviceId) {
         if(!this.trusted())return false;
         if (this.microphone != null && this.microphone.isOpen()) return true;
         try {
            AudioFormat format = new AudioFormat(16000.0f, 16, 1, true, false);
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);
            TargetDataLine line;
            if (deviceId == null || deviceId.isBlank() || deviceId.equals("default")) {
               line = AudioSystem.getTargetDataLine(format);
            } else {
               int mixerIndex = Integer.parseInt(deviceId);
               Mixer.Info[] mixers = AudioSystem.getMixerInfo();
               if (mixerIndex < 0 || mixerIndex >= mixers.length) throw new IllegalArgumentException("Устройство микрофона больше недоступно.");
               line = (TargetDataLine)AudioSystem.getMixer(mixers[mixerIndex]).getLine(info);
            }
            line.open(format, 8192);
            line.start();
            this.microphone = line;
            Thread worker = new Thread(() -> this.streamMicrophone(line), "zerde-microphone");
            worker.setDaemon(true);
            worker.start();
            this.microphoneError = "";
            return true;
         } catch (Exception error) {
            this.microphone = null;
            this.microphoneError = error.getMessage() == null ? "Микрофон недоступен." : error.getMessage();
            return false;
         }
      }

      public String microphoneError() { return this.microphoneError; }

      private void streamMicrophone(TargetDataLine line) {
         byte[] buffer = new byte[3200];
         try {
            while (this.microphone == line && line.isOpen()) {
               int count = line.read(buffer, 0, buffer.length);
               int length = count & ~1;
               if (length <= 0) continue;
               String audio = Base64.getEncoder().encodeToString(java.util.Arrays.copyOf(buffer, length));
               Platform.runLater(() -> {
                  if (this.owner.isTrusted()&&this.microphone==line) {
                     this.owner.webView.getEngine().executeScript("if(window.nativeMicChunk)window.nativeMicChunk('" + audio + "')");
                  }
               });
            }
         } catch (Exception error) {
            if (this.microphone == line) {
               Platform.runLater(() -> {
                  if (this.owner.isTrusted()) this.owner.webView.getEngine().executeScript("if(window.nativeMicError)window.nativeMicError()");
               });
            }
         }
      }

      public synchronized void stopMicrophone() {
         TargetDataLine line = this.microphone;
         this.microphone = null;
         if (line != null) {
            try { line.stop(); } catch (Exception ignored) {}
            try { line.close(); } catch (Exception ignored) {}
         }
      }

      public synchronized boolean playAudio(String encoded, double volumePercent) {
         if(!this.trusted()||encoded==null||encoded.length()>512000||!Double.isFinite(volumePercent))return false;
         try {
            if (encoded == null || encoded.isBlank()) return true;
            SourceDataLine line = this.speaker;
            if (line == null || !line.isOpen()) {
               AudioFormat format = new AudioFormat(24000.0f, 16, 1, true, false);
               line = AudioSystem.getSourceDataLine(format);
               line.open(format, 8192);
               line.start();
               this.speaker = line;
            }
            byte[] pcm = Base64.getDecoder().decode(encoded);
            double gain = Math.max(0.0, Math.min(1.5, volumePercent / 100.0));
            for (int i = 0; i + 1 < pcm.length; i += 2) {
               int sample = (short)((pcm[i] & 0xff) | (pcm[i + 1] << 8));
               int adjusted = (int)Math.round(sample * gain);
               adjusted = Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, adjusted));
               pcm[i] = (byte)(adjusted & 0xff);
               pcm[i + 1] = (byte)((adjusted >>> 8) & 0xff);
            }
            if (!this.speakerQueue.offer(pcm)) {
               this.speakerQueue.poll();
               this.speakerQueue.offer(pcm);
            }
            if (!this.speakerWorkerRunning) {
               this.speakerWorkerRunning = true;
               Thread worker = new Thread(this::writeSpeakerAudio, "zerde-speaker");
               worker.setDaemon(true);
               this.speakerWorker = worker;
               worker.start();
            }
            this.speakerError = "";
            return true;
         } catch (Exception error) {
            this.speakerError = error.getMessage() == null ? "Не удалось включить звук переводчика." : error.getMessage();
            return false;
         }
      }

      public String speakerError() { return this.speakerError; }

      private void writeSpeakerAudio() {
         try {
            while (this.speakerWorkerRunning) {
               byte[] pcm = this.speakerQueue.take();
               SourceDataLine line = this.speaker;
               if (line != null && line.isOpen()) line.write(pcm, 0, pcm.length);
            }
         } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
         } catch (Exception error) {
            this.speakerError = error.getMessage() == null ? "Не удалось воспроизвести звук звонка." : error.getMessage();
         }
      }

      public synchronized void stopAudio() {
         this.speakerWorkerRunning = false;
         this.speakerQueue.clear();
         Thread worker = this.speakerWorker;
         this.speakerWorker = null;
         if (worker != null) worker.interrupt();
         SourceDataLine line = this.speaker;
         this.speaker = null;
         if (line != null) {
            try { line.stop(); } catch (Exception ignored) {}
            try { line.flush(); } catch (Exception ignored) {}
            try { line.close(); } catch (Exception ignored) {}
         }
      }

      public void openExternal(String var1) {
         if(!this.trusted())return;
         try {
            URI var2 = URI.create(var1);
            if (!"https".equals(var2.getScheme())
               || !Set.of(
                     "accounts.google.com",
                     "console.cloud.google.com",
                     "aistudio.google.com",
                     "ai.google.dev",
                     "platform.openai.com",
                     "developers.openai.com",
                     "platform.claude.com",
                     "ollama.com"
                  )
                  .contains(var2.getHost())) {
               return;
            }

            Desktop.getDesktop().browse(var2);
         } catch (Exception var3) {
            Platform.runLater(() -> new Alert(AlertType.INFORMATION, "Откройте в браузере: " + var1, new ButtonType[0]).showAndWait());
         }
      }

      public void save(String var1, String var2) {
         if(!this.trusted()||var1==null||var2==null)return;
         Platform.runLater(() -> {
            if(!this.trusted())return;
            try {
               if (var2.length() > 150000000) {
                  throw new IllegalArgumentException("Файл слишком большой");
               }

               FileChooser var3 = new FileChooser();
               var3.setInitialFileName(Path.of(var1).getFileName().toString());
               File var4 = var3.showSaveDialog(this.stage);
               if (var4 != null) {
                  Files.write(var4.toPath(), Base64.getDecoder().decode(var2));
               }
            } catch (Exception var5) {
               new Alert(AlertType.ERROR, "Не удалось сохранить файл: " + var5.getMessage(), new ButtonType[0]).showAndWait();
            }
         });
      }
   }
}
