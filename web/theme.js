/*
 * Учебное описание ZerdeAI (RU).
 * Раннее применение выбранной темы до основной отрисовки страницы.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
/* Runs before CSS and remains compatible with a strict script CSP. */
(function () {
  try {
    var theme = localStorage.getItem('zerdeai-theme') || 'light';
    var dark = theme === 'dark' || (theme === 'system' && window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches);
    document.documentElement.setAttribute('data-theme', dark ? 'dark' : 'light');
  } catch (error) { document.documentElement.setAttribute('data-theme', 'light'); }
})();
