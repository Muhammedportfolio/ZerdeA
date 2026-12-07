/*
 * Учебное описание ZerdeAI (RU).
 * Создаёт PDF сертификата с векторным оформлением и динамическими данными выданной записи. Дизайн Legacy выбирает сервер по закрытому реестру, а не по желанию клиента.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.state.RenderingMode;

/** Selectable certificate text and vector artwork, filled from issued evidence. */
class CertificatePdf extends Util {
   static final Color GREEN=new Color(4,58,45), GOLD=new Color(179,141,52);
   static final Color INK=new Color(21,49,40), PAPER=new Color(252,250,243);
   final PDPageContentStream canvas;
   final PDType0Font font;
   CertificatePdf(PDPageContentStream canvas,PDType0Font font){this.canvas=canvas;this.font=font;}

   static String words(String lang,String ru,String kk,String en){return CourseLab.words(lang,ru,kk,en);}
   static String date(long time){
      return time<=0?"—":Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
   }
   /* Пояснение RU: Создаёт одностраничный PDF с встроенным шрифтом и текстом из фактической записи сертификата. */
   static byte[] render(Map certificate,String lang)throws Exception{
      try(var doc=new PDDocument();var bytes=new ByteArrayOutputStream();
          var source=CertificatePdf.class.getResourceAsStream("/assets/fonts/DejaVuSans.ttf")){
         check(source!=null,"Не найден шрифт сертификата");
         var font=PDType0Font.load(doc,source);
         var page=new PDPage(new PDRectangle(842,595));doc.addPage(page);
         try(var canvas=new PDPageContentStream(doc,page)){
            var view=new CertificatePdf(canvas,font);view.draw(certificate,lang);
         }
         doc.getDocumentInformation().setTitle("ZerdeAI — "+s(certificate,"title"));
         doc.save(bytes);return bytes.toByteArray();
      }
   }
   String safe(String value){
      StringBuilder result=new StringBuilder();
      value.codePoints().forEach(cp->{
         String ch=new String(Character.toChars(Character.isISOControl(cp)?32:cp));
         try{font.encode(ch);result.append(ch);}catch(Exception unsupported){result.append('?');}
      });
      return result.toString();
   }
   float width(String value,float size)throws Exception{return font.getStringWidth(safe(value))*size/1000;}
   void text(String value,float x,float y,float size,Color color,boolean bold)throws Exception{
      canvas.setNonStrokingColor(color);canvas.setStrokingColor(color);
      canvas.beginText();canvas.setFont(font,size);canvas.setRenderingMode(bold?RenderingMode.FILL_STROKE:RenderingMode.FILL);
      canvas.setLineWidth(.22f);canvas.newLineAtOffset(x,y);canvas.showText(safe(value));canvas.endText();
   }
   void center(String value,float x,float y,float size,Color color,boolean bold)throws Exception{
      text(value,x-width(value,size)/2,y,size,color,bold);
   }
   List<String> wrap(String value,float size,float maxWidth)throws Exception{
      var lines=new ArrayList<String>();String line="";
      for(String word:safe(value).split("\s+")){
         if(!line.isEmpty()&&width(line+" "+word,size)>maxWidth){lines.add(line);line="";}
         for(int cp:word.codePoints().toArray()){
            String ch=new String(Character.toChars(cp));
            if(width(line+ch,size)>maxWidth&&!line.isEmpty()){lines.add(line);line="";}
            line+=ch;
         }
         line+=" ";
      }
      if(!line.isBlank())lines.add(line.strip());
      if(lines.isEmpty())lines.add("—");return lines;
   }
   void polygon(Color color,float... xy)throws Exception{
      canvas.setNonStrokingColor(color);canvas.moveTo(xy[0],xy[1]);
      for(int i=2;i<xy.length;i+=2)canvas.lineTo(xy[i],xy[i+1]);
      canvas.closePath();canvas.fill();
   }
   void circle(float x,float y,float radius,Color color)throws Exception{
      float k=radius*.55228475f;canvas.setNonStrokingColor(color);canvas.moveTo(x+radius,y);
      canvas.curveTo(x+radius,y+k,x+k,y+radius,x,y+radius);
      canvas.curveTo(x-k,y+radius,x-radius,y+k,x-radius,y);
      canvas.curveTo(x-radius,y-k,x-k,y-radius,x,y-radius);
      canvas.curveTo(x+k,y-radius,x+radius,y-k,x+radius,y);canvas.fill();
   }
   void line(float x1,float y1,float x2,float y2,Color color,float size)throws Exception{
      canvas.setStrokingColor(color);canvas.setLineWidth(size);canvas.moveTo(x1,y1);canvas.lineTo(x2,y2);canvas.stroke();
   }
   /* Пояснение RU: Рисует светлое оформление либо закрытую серию Legacy и заполняет имя, курс, даты, ID и результат. */
   void draw(Map cert,String lang)throws Exception{
      boolean legacy=yes(cert,"legacyEdition");Color paper=legacy?new Color(3,24,19):PAPER,ink=legacy?new Color(240,237,219):INK,accent=legacy?new Color(224,193,104):GREEN;
      canvas.setNonStrokingColor(paper);canvas.addRect(0,0,842,595);canvas.fill();
      polygon(GREEN,575,595,842,595,842,450);
      polygon(GREEN,0,0,270,0,0,144);
      polygon(new Color(12,83,63),665,595,842,595,842,478);
      polygon(new Color(12,83,63),0,0,202,0,0,112);
      line(570,595,842,445,GOLD,5);line(0,148,278,0,GOLD,5);
      canvas.setStrokingColor(GOLD);canvas.setLineWidth(1.8f);canvas.addRect(17,17,808,561);canvas.stroke();
      canvas.setLineWidth(.45f);canvas.addRect(22,22,798,551);canvas.stroke();
      polygon(GREEN,48,546,69,557,90,546,69,535);
      polygon(GREEN,55,538,69,531,83,538,83,528,69,522,55,528);
      text("ZerdeAI",102,532,24,accent,true);
      if(legacy){
         canvas.setStrokingColor(new Color(18,62,46));canvas.setLineWidth(.35f);
         for(int k=0;k<16;k++){canvas.moveTo(10,80+k*12);canvas.curveTo(140,10+k*8,450,70+k*12,830,100+k*15);canvas.stroke();}
         polygon(new Color(7,40,30),658,576,789,576,789,509,724,490,658,509);
         line(658,576,658,509,GOLD,1);line(789,576,789,509,GOLD,1);
         center("LEGACY",724,554,13,accent,true);center("EDITION",724,536,13,accent,true);
         center(words(lang,"ДО ОБНОВЛЕНИЯ","ЖАҢАРТУҒА ДЕЙІН","PRE-UPDATE"),724,517,7.5f,ink,false);
      }
      if(yes(cert,"demo"))text(words(lang,"ОБРАЗЕЦ","ҮЛГІ","SAMPLE"),680,legacy?480:548,10,legacy?accent:Color.WHITE,true);
      center(words(lang,"СЕРТИФИКАТ","СЕРТИФИКАТ","CERTIFICATE"),421,476,39,accent,true);
      center(words(lang,"О ПРОХОЖДЕНИИ КУРСА","КУРСТЫ АЯҚТАҒАНЫ ТУРАЛЫ","OF COURSE COMPLETION"),421,448,15,accent,false);
      line(164,425,385,425,GOLD,1.3f);line(457,425,678,425,GOLD,1.3f);
      polygon(GOLD,405,425,421,433,437,425,421,417);
      if(legacy)center(words(lang,"ЗАКРЫТАЯ СЕРИЯ","ЖАБЫҚ СЕРИЯ","CLOSED EDITION")+"  "+lng(cert.get("legacyNumber"))+" / "+lng(cert.get("legacyTotal")),421,410,8.5f,accent,true);
      String version=cert.get("courseVersion") instanceof Number?"v"+cert.get("courseVersion"):s(cert,"courseRevision");
      if(!(cert.get("courseVersion") instanceof Number)&&version.length()>16)version=version.substring(0,16);
      String result=s(cert,"certificatePolicy").equals("all-required")
         ?words(lang,"Все обязательные проверки курса выполнены.","Курстың барлық міндетті тексерулері орындалды.","All required course assessments have been completed.")
         :words(lang,"Обязательные проверки, итоговый экзамен и практический проект выполнены.","Міндетті тексерулер, қорытынды емтихан және практикалық жоба орындалды.","Required assessments, the final exam and the practical project were passed.");
      if(legacy&&lng(cert.get("schemaVersion"))<2)result=words(lang,"Архивная запись о выдаче сертификата. Сохранённый результат — ","Сертификат беру туралы мұрағаттық жазба. Сақталған нәтиже — ","Archived certificate issuance record. Recorded result — ")+s(cert,"grade")+".";
      else result+=" "+words(lang,"Подтверждённых проверок — ","Расталған тексерулер — ","Verified assessments — ")+lng(cert.get("requiredAssessments"))+".";
      String period=lng(cert.get("periodStart"))>0?date(lng(cert.get("periodStart")))+" – "+date(lng(cert.get("periodEnd"))):"—";
      var labels=List.of(words(lang,"Студент","Студент","Student"),words(lang,"Курс","Курс","Course"),
         words(lang,"Результат","Нәтиже","Result"),words(lang,"Период обучения","Оқу кезеңі","Learning period"),
         words(lang,"ID сертификата","Сертификат ID","Certificate ID"),(cert.get("courseVersion") instanceof Number?words(lang,"Версия курса","Курс нұсқасы","Course version"):words(lang,"Ревизия курса","Курс ревизиясы","Course revision")),
         words(lang,"Дата выдачи","Берілген күні","Issue date"),words(lang,"Примечание","Ескертпе","Note"));
      var values=List.of(s(cert,"name"),s(cert,"title"),result,period,s(cert,"id").toUpperCase(),version,date(lng(cert.get("date"))),
         words(lang,"Электронный сертификат платформы. Не является государственным документом об образовании.","Платформаның электрондық сертификаты. Мемлекеттік білім туралы құжат емес.","Electronic platform certificate. Not a state-accredited educational qualification."));
      float size=12;var wrapped=new ArrayList<List<String>>();float height;
      do{
         wrapped.clear();height=0;
         for(String value:values){var row=wrap(value,size,348);wrapped.add(row);height+=Math.max(31,row.size()*(size+3)+12);}
         if(height<=315||size<=8.5f)break;size-=.5f;
      }while(true);
      float y=399;
      for(int i=0;i<labels.size();i++){
         text(labels.get(i),63,y,10.3f,ink,false);
         int index=0;for(String row:wrapped.get(i)){text(row,246,y-index*(size+3),size,ink,i<2);index++;}
         float h=Math.max(31,wrapped.get(i).size()*(size+3)+12);
         line(62,y-h+12,600,y-h+12,new Color(206,195,165),.45f);y-=h;
      }
      if(yes(cert,"previousRevision"))text(words(lang,"Выдан для предыдущей версии курса.","Курстың алдыңғы нұсқасы үшін берілген.","Issued for a previous version of this course."),63,48,8,ink,false);
      // The emblem is platform artwork, independent of the student's grade.
      polygon(GREEN,690,291,723,280,704,208,689,228,671,221);
      polygon(GREEN,723,282,748,296,768,221,748,230,735,211);
      float cx=722,cy=344;canvas.setNonStrokingColor(GOLD);
      for(int i=0;i<80;i++){double angle=i*Math.PI/40;float r=i%2==0?64:60;
         float x=cx+(float)Math.cos(angle)*r,yy=cy+(float)Math.sin(angle)*r;
         if(i==0)canvas.moveTo(x,yy);else canvas.lineTo(x,yy);}
      canvas.closePath();canvas.fill();circle(cx,cy,55,new Color(220,185,89));circle(cx,cy,50,paper);circle(cx,cy,48,legacy?new Color(8,48,35):GOLD);
      center(legacy?"Z": "</>",cx,cy-6,26,legacy?accent:paper,true);
      center(legacy?"LEGACY":"ZERDEAI",cx,cy-28,8,legacy?accent:paper,true);
      line(655,159,789,159,GOLD,1.2f);
      center("ZerdeAI",722,135,19,accent,true);
      center(words(lang,"Образовательная","Білім беру","Learning"),722,115,10,ink,false);
      center(words(lang,"платформа","платформасы","platform"),722,101,10,ink,false);
   }
}
