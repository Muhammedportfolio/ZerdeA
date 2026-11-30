import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class CreateCppCourse {
  static Map<String,Object> lesson(String title, String content) {
    return Util.m("id",Util.id(),"title",title,"type","text","content",content);
  }
  static Map<String,Object> section(String title, Map<String,Object>... lessons) {
    return Util.m("id",Util.id(),"title",title,"lessons",new ArrayList<>(List.of(lessons)));
  }
  public static void main(String[] args) throws Exception {
    try (Database db = new Database(Path.of(args[0]), true)) {
      Map<String,Object> teacher = db.get("users","teacher-main");
      List<Map<String,Object>> sections = List.of(
        section("1. Старт и первая программа",
          lesson("Что такое C++ и как запускается программа", "C++ — компилируемый язык: исходный файл сначала переводится компилятором в исполняемую программу. Основной цикл работы: написать код → собрать → запустить → проверить результат. Для примеров подойдут Visual Studio Community или VS Code с компилятором MinGW-w64; на занятии важно проверить, что команда g++ доступна в терминале."),
          lesson("Первая программа: Hello, world!", "Подключите библиотеку ввода-вывода и создайте точку входа main.\n\n#include <iostream>\nint main() {\n    std::cout << \"Hello, world!\\n\";\n    return 0;\n}\n\nСохраните файл как main.cpp и соберите командой g++ -std=c++17 main.cpp -o app. Разберите назначение #include, main, фигурных скобок, std::cout и return 0.")),
        section("2. Типы, переменные и ввод-вывод",
          lesson("Переменные и базовые типы", "Переменная хранит значение определённого типа. Частые типы: int — целое число, double — дробное, char — символ, bool — истина/ложь, std::string — текст.\n\nint age = 18;\ndouble temperature = 21.5;\nbool active = true;\n\nВыбирайте тип по смыслу данных и задавайте понятные имена. Объявляйте переменную рядом с местом, где она нужна."),
          lesson("Ввод и вывод данных", "Для ввода используйте std::cin, для вывода — std::cout.\n\n#include <iostream>\nint main() {\n    int a, b;\n    std::cin >> a >> b;\n    std::cout << a + b << '\\n';\n}\n\nПрактика: прочитать два целых числа и вывести их сумму, разность и произведение. Проверьте программу на положительных числах, нуле и отрицательных значениях."),
          lesson("Операторы и выражения", "Арифметика: +, -, *, /, %. Для целых чисел 7 / 2 даёт 3, поэтому для дробного результата используйте double. Сравнения ==, !=, <, >, <=, >= возвращают bool. Логические операции: && (и), || (или), ! (не). Не путайте присваивание = и сравнение ==.")),
        section("3. Условия и циклы",
          lesson("Условный оператор if/else", "Условие выбирает ветку кода.\n\nif (score >= 50) {\n    std::cout << \"Зачёт\";\n} else {\n    std::cout << \"Нужно повторить\";\n}\n\nДля нескольких диапазонов используйте else if. Составьте программу, которая определяет знак числа и отдельно сообщает, является ли число чётным."),
          lesson("Цикл for", "Цикл for удобен, когда известно число повторений: for (инициализация; условие; шаг).\n\nint sum = 0;\nfor (int i = 1; i <= 5; ++i) {\n    sum += i;\n}\nstd::cout << sum;\n\nПроследите значения i и sum по шагам. Измените программу, чтобы она считала сумму чисел от 1 до n."),
          lesson("Циклы while и break", "Цикл while повторяется, пока условие истинно. Он удобен, когда число повторений заранее неизвестно.\n\nint value;\nwhile (std::cin >> value && value != 0) {\n    std::cout << value * value << '\\n';\n}\n\nНоль завершает ввод. Убедитесь, что внутри цикла меняется состояние, влияющее на условие, иначе цикл может стать бесконечным.")),
        section("4. Функции и коллекции",
          lesson("Функции и параметры", "Функция выделяет повторно используемое действие.\n\nint square(int x) {\n    return x * x;\n}\n\nint main() {\n    std::cout << square(4);\n}\n\nТип перед именем — тип результата; параметры перечисляются в скобках. Функция void ничего не возвращает. Практика: написать функции для максимума двух чисел и проверки чётности."),
          lesson("Массивы и std::vector", "Массив хранит фиксированное количество значений одного типа. Для размера, который может меняться, используйте std::vector.\n\n#include <vector>\nstd::vector<int> values = {4, 7, 2};\nvalues.push_back(9);\nstd::cout << values[0];\n\nИндексация начинается с 0. Для безопасного доступа применяйте at(), а размер узнавайте через size(). Практика: найти сумму и максимум списка чисел."),
          lesson("Строки и простая обработка", "std::string хранит последовательность символов. Подключите <string>. Полезные операции: size() — длина, сравнение через ==, соединение через +.\n\n#include <string>\nstd::string name;\nstd::cin >> name;\nstd::cout << \"Привет, \" << name;\n\nПрактика: прочитать строку и посчитать количество символов. Обсудите, что оператор >> читает до пробела, а std::getline читает всю строку.")),
        section("5. Классы и итоговая практика",
          lesson("Классы и объекты", "Класс описывает данные и действия объекта.\n\nclass Counter {\nprivate:\n    int value = 0;\npublic:\n    void increment() { ++value; }\n    int get() const { return value; }\n};\n\nCounter c; c.increment();\nstd::cout << c.get();\n\nprivate скрывает внутреннее состояние, public задаёт доступный интерфейс. const после метода означает, что он не меняет объект."),
          lesson("Итоговая работа: консольный список задач", "Соберите небольшую программу-список задач. Храните задачи в std::vector<std::string>. Сделайте меню: показать список, добавить задачу, удалить задачу по номеру, выйти. Разбейте действия на функции, проверьте пустой список и неверный номер. Перед сдачей добавьте описание сборки и 3 тестовых сценария."))
      );
      Map<String,Object> course = Util.m("title","Основы C++: от первых программ до ООП",
        "description","Практический курс для начинающих: настройка компилятора, базовый синтаксис C++, ввод и вывод, условия, циклы, функции, коллекции и основы классов. К концу курса студент соберёт консольный список задач.",
        "kind","mixed","groups",List.of(),"students",List.of(),"materialIds",List.of(),
        "sections",sections,"published",false);
      Map<String,Object> saved = new Service(db).courseSave(teacher,course);
      System.out.println("Created C++ course draft: " + Util.s(saved,"id") + "; sections=" + sections.size() + "; lessons=" + sections.stream().mapToInt(s -> Util.list(s,"lessons").size()).sum());
    }
  }
}
