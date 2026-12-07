/*
 * Учебное описание ZerdeAI (RU).
 * Регрессионные тесты. Проверки доверенных origin и безопасного разбора документов/экспорта. Тестовый main запускается сценариями scripts/test.ps1 и scripts/test.py.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Headless tests; no claim of an actual Windows WebView or microphone test. */
class OriginAndDocumentTest extends Util {
 static int checks;
 static void ok(boolean condition,String name){if(!condition)throw new AssertionError(name);checks++;System.out.println("PASS "+name);}
 public static void main(String[] args)throws Exception{
  ok(TrustedOrigin.same("http://localhost:8080/","http://localhost:8080/lesson?q=1#part"),"same origin permits different routes and fragments");
  ok(TrustedOrigin.same("HTTPS://School.Example/","https://school.example:443/path"),"HTTPS default port and host case are normalized");
  ok(!TrustedOrigin.same("https://school.example/","http://school.example/"),"scheme change is rejected");
  ok(!TrustedOrigin.same("http://localhost:8080/","http://localhost:8081/"),"port change is rejected");
  ok(!TrustedOrigin.same("http://localhost:8080/","http://127.0.0.1:8080/"),"different host aliases are distinct origins");
  ok(!TrustedOrigin.same("https://school.example/","https://school.example.evil.test/"),"lookalike host is rejected");
  ok(!TrustedOrigin.same("https://school.example/","https://school.example@evil.test/"),"credentials-style host confusion is rejected");
  ok(!TrustedOrigin.allowed("file:///etc/passwd")&&!TrustedOrigin.allowed("javascript:alert(1)")&&!TrustedOrigin.allowed("data:text/html,test"),"non-network origins cannot receive native bridge");
  ok(!TrustedOrigin.allowed("//school.example/")&&!TrustedOrigin.allowed("https://school.example:99999/"),"relative URLs and invalid ports are rejected");
  ok(TrustedOrigin.same("http://[::1]:8080/","http://[::1]:8080/test"),"explicit IPv6 loopback origin is supported");
  String longText="Ж".repeat(600000);var chunks=Documents.extract("long.txt",longText.getBytes(StandardCharsets.UTF_8));
  ok(chunks.size()==120,"600000-character text produces all 120 chunks without short overflow");
  ok(chunks.stream().map(Util::obj).map(x->s(x,"text")).reduce("",String::concat).equals(longText),"long text round-trips without truncation");
  ok(s(obj(chunks.get(119)),"ref").equals("f120"),"text fragment IDs remain ordered past 32767 characters");
  boolean tooLong=false;try{Documents.extract("too-long.md",("x".repeat(600001)).getBytes(StandardCharsets.UTF_8));}catch(IllegalArgumentException expected){tooLong=true;}ok(tooLong,"document character limit is enforced");
  ByteArrayOutputStream bytes=new ByteArrayOutputStream();
  try(ZipOutputStream z=new ZipOutputStream(bytes)){z.putNextEntry(new ZipEntry("word/document.xml"));z.write(("<!DOCTYPE foo [<!ENTITY external SYSTEM 'file:///definitely-not-a-real-secret'>]><w:document xmlns:w='http://schemas.openxmlformats.org/wordprocessingml/2006/main'><w:body><w:p>&external;</w:p></w:body></w:document>").getBytes(StandardCharsets.UTF_8));z.closeEntry();}
  boolean xxe=false;try{Documents.extract("xxe.docx",bytes.toByteArray());}catch(Exception expected){xxe=true;}ok(xxe,"DOCX parser rejects external entity declaration");
  byte[] document="<w:document xmlns:w='http://schemas.openxmlformats.org/wordprocessingml/2006/main'><w:body><w:p>Valid text</w:p></w:body></w:document>".getBytes(StandardCharsets.UTF_8);
  ByteArrayOutputStream bomb=new ByteArrayOutputStream();
  try(ZipOutputStream z=new ZipOutputStream(bomb)){z.putNextEntry(new ZipEntry("word/media/oversized.bin"));byte[] chunk=new byte[8192];for(int i=0;i<4097;i++)z.write(chunk);z.closeEntry();z.putNextEntry(new ZipEntry("word/document.xml"));z.write(document);z.closeEntry();}
  boolean inflated=false;try{Documents.extract("inflated.docx",bomb.toByteArray());}catch(IllegalArgumentException expected){inflated=true;}ok(inflated,"DOCX limits actual cumulative inflated bytes before document XML");
  ByteArrayOutputStream many=new ByteArrayOutputStream();
  try(ZipOutputStream z=new ZipOutputStream(many)){for(int i=0;i<2049;i++){z.putNextEntry(new ZipEntry("padding/"+i));z.closeEntry();}z.putNextEntry(new ZipEntry("word/document.xml"));z.write(document);z.closeEntry();}
  boolean entries=false;try{Documents.extract("many.docx",many.toByteArray());}catch(IllegalArgumentException expected){entries=true;}ok(entries,"DOCX archive entry count is bounded");
  ByteArrayOutputStream xmlSize=new ByteArrayOutputStream();
  try(ZipOutputStream z=new ZipOutputStream(xmlSize)){z.putNextEntry(new ZipEntry("word/document.xml"));z.write(new byte[4000001]);z.closeEntry();}
  boolean largeXml=false;try{Documents.extract("large-xml.docx",xmlSize.toByteArray());}catch(IllegalArgumentException expected){largeXml=true;}ok(largeXml,"DOCX XML payload has its own 4MB bound");
  ByteArrayOutputStream normal=new ByteArrayOutputStream();
  try(ZipOutputStream z=new ZipOutputStream(normal)){z.putNextEntry(new ZipEntry("styles/style.xml"));z.write("<style/>".getBytes(StandardCharsets.UTF_8));z.closeEntry();z.putNextEntry(new ZipEntry("word/document.xml"));z.write(document);z.closeEntry();}
  ok(s(obj(Documents.extract("normal.docx",normal.toByteArray()).get(0)),"text").equals("Valid text"),"ordinary DOCX with preceding entries still imports");
  var cells=new ArrayList<String>();for(int i=0;i<27;i++)cells.add("Column "+i);cells.set(0,"Қайрат \u0000 \u0001 <&> 😀");cells.set(26,"=SUM(1,2)");
  byte[] workbook=Excel.table(List.of(cells));String sheet="";
  try(ZipInputStream z=new ZipInputStream(new ByteArrayInputStream(workbook))){ZipEntry e;while((e=z.getNextEntry())!=null)if(e.getName().equals("xl/worksheets/sheet1.xml")){sheet=new String(z.readAllBytes(),StandardCharsets.UTF_8);break;}}
  var factory=javax.xml.parsers.DocumentBuilderFactory.newInstance();factory.setNamespaceAware(true);var parsed=factory.newDocumentBuilder().parse(new ByteArrayInputStream(sheet.getBytes(StandardCharsets.UTF_8)));
  ok(parsed.getElementsByTagNameNS("http://schemas.openxmlformats.org/spreadsheetml/2006/main","c").getLength()==27,"XLSX containing invalid controls is sanitized into parseable XML");
  ok(sheet.contains("r=\"AA1\"")&&Excel.column(16383).equals("XFD"),"Excel addresses handle AA and the last supported column");
  ok(sheet.contains("Қайрат")&&sheet.contains("😀")&&!sheet.contains("\u0000"),"XLSX preserves Kazakh and valid Unicode while removing invalid controls");
  ok(sheet.contains("=SUM(1,2)")&&!sheet.contains("<f>"),"spreadsheet input remains a string rather than an executable formula");
  System.out.println("OriginAndDocumentTest: "+checks+" checks passed; native JavaFX navigation requires Windows validation.");
 }
}
