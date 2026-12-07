/*
 * Учебное описание ZerdeAI (RU).
 * Общий экспорт журнала и аналитических материалов в PDF/XLSX. Получает уже разрешённые данные от учебных модулей и оформляет документ.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
import java.util.*;
import java.io.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.*;

class JournalExport extends Util {
   static Map<String,Object> export(Map<String,Object> user,Map<String,Object> data)throws Exception{
      teacher(user);
      var rows=new ArrayList<List<String>>();
      for(Object obj:list(data,"rows")){
         var row=new ArrayList<String>();
         for(Object cell:arr(obj)){check(cell instanceof String && ((String)cell).length()<=10000,"Некорректная ячейка");row.add((String)cell);}
         check(row.size()==10&&rows.size()<10000,"Некорректная таблица");rows.add(row);
      }
      check(!rows.isEmpty(),"Таблица пуста");
      String format=req(data,"format",8);
      check(Set.of("pdf","xlsx").contains(format),"Неизвестный формат");
      byte[] bytes=format.equals("xlsx")?Excel.table(rows):pdf(rows,StudentAnalytics.language(user));
      return m("data",Base64.getEncoder().encodeToString(bytes));
   }
   static byte[] pdf(List<List<String>> rows)throws Exception{
      return pdf(rows,"ru");
   }
   static byte[] pdf(List<List<String>> rows,String language)throws Exception{
      var source=new ArrayList<String>();source.add(StudentAnalytics.text(language,"Журнал оценок","Бағалар журналы","Grade journal"));
      for(int i=1;i<rows.size();i++){
         source.add("");
         for(int j=0;j<10;j++)source.add(rows.get(0).get(j)+": "+rows.get(i).get(j));
      }
      return document(source);
   }
   static byte[] document(List<String> source)throws Exception{
      try(var doc=new PDDocument();var out=new ByteArrayOutputStream()){
         PDType0Font font;
         try (var stream=JournalExport.class.getResourceAsStream("/assets/fonts/DejaVuSans.ttf")) {
            check(stream!=null,"Не найден встроенный шрифт PDF. Пересоберите приложение вместе с assets/fonts.");
            font=PDType0Font.load(doc,stream);
         }
         var lines=new ArrayList<String>();
         for(String value:source){
               StringBuilder line=new StringBuilder();float width=0;
               for(int cp:value.codePoints().toArray()){
                  String ch=new String(Character.toChars(Character.isISOControl(cp)?32:cp));
                  float w;try{w=font.getStringWidth(ch)/100;}catch(IllegalArgumentException ex){ch="?";w=6;}
                  if(width+w>515){lines.add(line.toString());line.setLength(0);width=0;}
                  line.append(ch);width+=w;
               }
               lines.add(line.toString());
         }
         for(int start=0;start<lines.size();start+=49){
            var page=new PDPage();doc.addPage(page);
            try(var stream=new PDPageContentStream(doc,page)){
               stream.beginText();stream.setFont(font,10);stream.setLeading(15);stream.newLineAtOffset(40,750);
               for(int i=start;i<Math.min(start+49,lines.size());i++){stream.showText(lines.get(i));stream.newLine();}
               stream.endText();
            }
         }
         doc.save(out);return out.toByteArray();
      }
   }
}
