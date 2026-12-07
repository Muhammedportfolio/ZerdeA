/*
 * Учебное описание ZerdeAI (RU).
 * Создаёт XLSX средствами Java и XML/ZIP. Экранирует значения и записывает пользовательский текст как текстовые ячейки, чтобы он не становился формулой.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

class Excel extends Util {
   static String scaled(Map row, String key) {
      Object points = row.get(key);
      int total = n(row.get("total"));
      if (!(points instanceof Number) || total <= 0 || !"submitted".equals(s(row,"status"))) return "";
      return Long.toString(Math.round(100.0 * ((Number)points).doubleValue() / total));
   }

   static String xml(String value) {
      if(value==null)return "";
      StringBuilder valid=new StringBuilder();
      value.codePoints().filter(cp->cp==9||cp==10||cp==13||cp>=32&&cp<=0xD7FF||cp>=0xE000&&cp<=0xFFFD||cp>=0x10000&&cp<=0x10FFFF).forEach(valid::appendCodePoint);
      return valid.toString().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
   }

   static String column(int zeroBased){
      check(zeroBased>=0&&zeroBased<16384,"Слишком много столбцов Excel");
      StringBuilder name=new StringBuilder();
      for(int n=zeroBased+1;n>0;n=(n-1)/26)name.append((char)('A'+(n-1)%26));
      return name.reverse().toString();
   }

   static void entry(ZipOutputStream var0, String var1, String var2) throws Exception {
      var0.putNextEntry(new ZipEntry(var1));
      var0.write(var2.getBytes(StandardCharsets.UTF_8));
      var0.closeEntry();
   }

   static byte[] export(List<Map<String, Object>> var0) throws Exception {
         ArrayList<List<String>> var4 = new ArrayList<>();
         var4.add(List.of("ФИО", "Задание", "Версия", "Баллы", "Всего", "Первичная оценка", "Комментарий"));

         for (Map var6 : var0) {
            var4.add(
               List.of(
                  s(var6, "student"),
                  s(var6, "title"),
                  String.valueOf(var6.get("version")),
                  scaled(var6,"score"),
                  "100",
                  scaled(var6,"originalScore"),
                  s(var6, "comment")
               )
            );
         }

      return table(var4);
   }

   static byte[] table(List<List<String>> var4) throws Exception {
      ByteArrayOutputStream var1 = new ByteArrayOutputStream();

      try (ZipOutputStream var2 = new ZipOutputStream(var1)) {
         entry(
            var2,
            "[Content_Types].xml",
            "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/></Types>"
         );
         entry(
            var2,
            "_rels/.rels",
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>"
         );
         entry(
            var2,
            "xl/workbook.xml",
            "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets><sheet name=\"Результаты\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>"
         );
         entry(
            var2,
            "xl/_rels/workbook.xml.rels",
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/></Relationships>"
         );
         StringBuilder var3 = new StringBuilder("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>");
         int var11 = 0;

         for (List var7 : var4) {
            var3.append("<row r=\"").append(++var11).append("\">");

            for (int var8 = 0; var8 < var7.size(); var8++) {
               var3.append("<c r=\"")
                  .append(column(var8))
                  .append(var11)
                  .append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                  .append(xml((String)var7.get(var8)))
                  .append("</t></is></c>");
            }

            var3.append("</row>");
         }

         var3.append("</sheetData></worksheet>");
         entry(var2, "xl/worksheets/sheet1.xml", var3.toString());
      }

      return var1.toByteArray();
   }
}
