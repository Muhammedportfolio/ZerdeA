-- Optional READ-ONLY diagnostics for an already configured ZerdeAI PostgreSQL.
-- Not run by the application. No credentials or personal record bodies are printed.
BEGIN READ ONLY;

SELECT kind, count(*) AS record_count
FROM zerdeai.records
GROUP BY kind
ORDER BY kind;

SELECT count(*) AS malformed_identity_records
FROM zerdeai.records
WHERE jsonb_typeof(body) <> 'object'
   OR NOT (body ? 'id')
   OR body ->> 'id' IS DISTINCT FROM id;

SELECT count(*) AS invalid_nonnull_journal_grades
FROM zerdeai.records
WHERE kind = 'journalMarks'
  AND body ? 'grade'
  AND body -> 'grade' <> 'null'::jsonb
  AND CASE
        WHEN jsonb_typeof(body -> 'grade') = 'number'
        THEN (body ->> 'grade')::numeric < 0
          OR (body ->> 'grade')::numeric > 100
          OR trunc((body ->> 'grade')::numeric) <> (body ->> 'grade')::numeric
        ELSE true
      END;

ROLLBACK;
