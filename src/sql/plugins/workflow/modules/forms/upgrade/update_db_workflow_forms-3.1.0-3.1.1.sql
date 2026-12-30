-- liquibase formatted sql
--
-- Brings a database of the released 3.1.0 to 3.1.1. These changes were first written in update_db_workflow_forms-3.0.2-3.1.0.sql, after
-- 3.1.0 was built: a database already at 3.1.0 never runs a script whose target is 3.1.0 or below. The guards mark a change that is
-- already there as ran. The decoding changesets rewrite the data once: they are guarded on the former changesets, whatever their result.
--

-- changeset workflow-forms:update_db_workflow_forms-3.1.0-3.1.1-linkedvalues-source-value.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.tables t WHERE t.table_schema = database() AND t.table_name = 'workflow_task_linkedvaluesformresponse_config_value' AND NOT EXISTS (SELECT 1 FROM information_schema.columns c WHERE c.table_schema = t.table_schema AND c.table_name = t.table_name AND c.column_name = 'question_source_value')
-- comment formerly update_db_workflow_forms-3.0.2-3.1.0-linkedvalues-source-value.sql
-- LUT-36212: catch-up of workflow-forms:update_db_workflow_forms-3.0.1-3.0.2-linkedvalues-source-value.sql and
-- ...-target-value.sql (LUT-36074), added to the develop branch after the 3.0.2 release was cut: a database installed or
-- upgraded at 3.0.2 never runs them. update_db_workflow_forms-2.3.0-2.3.1.sql created the linked values table without
-- question_source_value and question_target_value (WFFORMS-117), which the create script and
-- LinkedValuesFormResponseConfigValueDAO have: every database coming from 2.3.0 or older lacks them, and the linked values
-- task fails with an SQL error. Each column is added only if the table exists and the column is missing (schema state,
-- MARK_RAN otherwise: the databases created at 2.3.1 or later, or that ran the original changesets), for MariaDB/MySQL
-- below and for PostgreSQL in the twins. They run before the decoding below, which reads these columns.
ALTER TABLE workflow_task_linkedvaluesformresponse_config_value ADD COLUMN question_source_value VARCHAR(255) DEFAULT NULL;

-- changeset workflow-forms:update_db_workflow_forms-3.1.0-3.1.1-linkedvalues-source-value-postgresql.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.tables t WHERE t.table_schema = current_schema() AND t.table_name = 'workflow_task_linkedvaluesformresponse_config_value' AND NOT EXISTS (SELECT 1 FROM information_schema.columns c WHERE c.table_schema = t.table_schema AND c.table_name = t.table_name AND c.column_name = 'question_source_value')
-- comment formerly update_db_workflow_forms-3.0.2-3.1.0-linkedvalues-source-value-postgresql.sql
-- LUT-36212: see the first block of this file (question_source_value, PostgreSQL twin).
ALTER TABLE workflow_task_linkedvaluesformresponse_config_value ADD COLUMN question_source_value VARCHAR(255) DEFAULT NULL;

-- changeset workflow-forms:update_db_workflow_forms-3.1.0-3.1.1-linkedvalues-target-value.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.tables t WHERE t.table_schema = database() AND t.table_name = 'workflow_task_linkedvaluesformresponse_config_value' AND NOT EXISTS (SELECT 1 FROM information_schema.columns c WHERE c.table_schema = t.table_schema AND c.table_name = t.table_name AND c.column_name = 'question_target_value')
-- comment formerly update_db_workflow_forms-3.0.2-3.1.0-linkedvalues-target-value.sql
-- LUT-36212: see the first block of this file (question_target_value).
ALTER TABLE workflow_task_linkedvaluesformresponse_config_value ADD COLUMN question_target_value VARCHAR(255) DEFAULT NULL;

-- changeset workflow-forms:update_db_workflow_forms-3.1.0-3.1.1-linkedvalues-target-value-postgresql.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.tables t WHERE t.table_schema = current_schema() AND t.table_name = 'workflow_task_linkedvaluesformresponse_config_value' AND NOT EXISTS (SELECT 1 FROM information_schema.columns c WHERE c.table_schema = t.table_schema AND c.table_name = t.table_name AND c.column_name = 'question_target_value')
-- comment formerly update_db_workflow_forms-3.0.2-3.1.0-linkedvalues-target-value-postgresql.sql
-- LUT-36212: see the first block of this file (question_target_value, PostgreSQL twin).
ALTER TABLE workflow_task_linkedvaluesformresponse_config_value ADD COLUMN question_target_value VARCHAR(255) DEFAULT NULL;

-- changeset workflow-forms:update_db_workflow_forms-3.1.0-3.1.1-decode-entities.sql
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-sql-check expectedResult:0 SELECT COUNT(1) FROM DATABASECHANGELOG WHERE ID='update_db_workflow_forms-3.0.1-3.0.2.sql' AND AUTHOR='workflow-forms'
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM DATABASECHANGELOG WHERE ID = 'update_db_workflow_forms-3.0.2-3.1.0-decode-entities.sql' AND AUTHOR = 'workflow-forms'
-- comment formerly update_db_workflow_forms-3.0.2-3.1.0-decode-entities.sql
-- LUT-36212: catch-up of workflow-forms:update_db_workflow_forms-3.0.1-3.0.2.sql (LUT-34109), added to the develop
-- branch after the 3.0.2 release was cut: a database installed or upgraded at 3.0.2 never runs it. Its body is
-- copied as is below. Guarded by the original id: a database that already ran it (installed before 3.0.2 and upgraded
-- with a later snapshot or beta), or that recorded it at install (fresh install of a later version, data never filtered),
-- marks this block as ran without decoding a second time. The decoding assumes that the data was typed under the
-- input filter of lutece-core 8.0.x; back up the database before the upgrade.
-- comment decodes, once, the HTML entities the removed input filter of lutece-core 8 (sanitizeFilterMode, LUT-34109) wrote into the plain text values: the default message of the resubmit and complete tasks and its copies shown to the user, and the response values the tasks compare with or write into the form responses (genericattributes decodes the responses: the values must follow, or the conditions no longer match). The question codes and the histories of the edited responses are left as they are.
-- This block rewrites the data of the site. Back up the database before the upgrade. It must run ONCE only: run
-- again, it would decode a second time a text that really holds an entity (a typed &lt; stored as &amp;lt; becomes &lt;
-- once, then < the second time). Only the values matching LIKE '%&%;%' are concerned; to list them before the upgrade,
-- run the WHERE clauses below in a SELECT.
UPDATE workflow_task_resubmit_response_cf SET default_message = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(default_message, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE default_message LIKE '%&%;%';
UPDATE workflow_task_complete_response_cf SET default_message = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(default_message, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE default_message LIKE '%&%;%';
UPDATE workflow_task_resubmit_response SET message = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(message, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE message LIKE '%&%;%';
UPDATE workflow_task_complete_response SET message = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(message, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE message LIKE '%&%;%';
UPDATE workflow_task_editformresponse_config_value SET response = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(response, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE response LIKE '%&%;%';
UPDATE workflow_state_controller_form_response_value SET response_value = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(response_value, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE response_value LIKE '%&%;%';
UPDATE workflow_task_linkedvaluesformresponse_config_value SET question_source_value = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(question_source_value, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE question_source_value LIKE '%&%;%';
UPDATE workflow_task_linkedvaluesformresponse_config_value SET question_target_value = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(question_target_value, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE question_target_value LIKE '%&%;%';

-- changeset workflow-forms:update_db_workflow_forms-3.1.0-3.1.1-decode-entities-history.sql
-- preconditions onFail:MARK_RAN onError:MARK_RAN
-- precondition-sql-check expectedResult:0 SELECT COUNT(1) FROM DATABASECHANGELOG WHERE ID='update_db_workflow_forms-3.0.1-3.0.2.sql-decode-entities-history' AND AUTHOR='workflow-forms'
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM DATABASECHANGELOG WHERE ID = 'update_db_workflow_forms-3.0.2-3.1.0-decode-entities-history.sql' AND AUTHOR = 'workflow-forms'
-- comment formerly update_db_workflow_forms-3.0.2-3.1.0-decode-entities-history.sql
-- LUT-36212: catch-up of workflow-forms:update_db_workflow_forms-3.0.1-3.0.2.sql-decode-entities-history (LUT-34109), added to the develop
-- branch after the 3.0.2 release was cut: a database installed or upgraded at 3.0.2 never runs it. Its body is
-- copied as is below. Guarded by the original id: a database that already ran it (installed before 3.0.2 and upgraded
-- with a later snapshot or beta), or that recorded it at install (fresh install of a later version, data never filtered),
-- marks this block as ran without decoding a second time. The decoding assumes that the data was typed under the
-- input filter of lutece-core 8.0.x; back up the database before the upgrade.
-- comment decodes, once, the HTML entities the removed input filter of lutece-core 8 (sanitizeFilterMode, LUT-34109) wrote into the previous and new values of the edit, complete and resubmit response histories: they join the answers as stored (genericattributes decodes them) or as typed, the back office shows them escaped. The values of a question whose entry is a rich text one are left as they are, as genericattributes leaves its answers.
-- This block rewrites the data of the site. Back up the database before the upgrade. It must run ONCE only: run
-- again, it would decode a second time a text that really holds an entity (a typed &lt; stored as &amp;lt; becomes &lt;
-- once, then < the second time). Only the values matching LIKE '%&%;%' are concerned; to list them before the upgrade,
-- run the WHERE clauses below in a SELECT.
UPDATE workflow_task_forms_editresponse_history SET previous_value = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(previous_value, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE previous_value LIKE '%&%;%' AND id_question NOT IN ( SELECT q.id_question FROM forms_question q, genatt_field f WHERE f.id_entry = q.id_entry AND f.code = 'richtext' AND f.value = 'true' );
UPDATE workflow_task_forms_editresponse_history SET new_value = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(new_value, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE new_value LIKE '%&%;%' AND id_question NOT IN ( SELECT q.id_question FROM forms_question q, genatt_field f WHERE f.id_entry = q.id_entry AND f.code = 'richtext' AND f.value = 'true' );
UPDATE workflow_task_complete_response_history SET new_value = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(new_value, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE new_value LIKE '%&%;%' AND id_question NOT IN ( SELECT q.id_question FROM forms_question q, genatt_field f WHERE f.id_entry = q.id_entry AND f.code = 'richtext' AND f.value = 'true' );
UPDATE workflow_task_resubmit_response_history SET previous_value = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(previous_value, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE previous_value LIKE '%&%;%' AND id_question NOT IN ( SELECT q.id_question FROM forms_question q, genatt_field f WHERE f.id_entry = q.id_entry AND f.code = 'richtext' AND f.value = 'true' );
UPDATE workflow_task_resubmit_response_history SET new_value = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(new_value, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE new_value LIKE '%&%;%' AND id_question NOT IN ( SELECT q.id_question FROM forms_question q, genatt_field f WHERE f.id_entry = q.id_entry AND f.code = 'richtext' AND f.value = 'true' );
