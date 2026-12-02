-- courses.category: widen, translate, then narrow (MySQL ENUM is not transactional DDL)
ALTER TABLE courses MODIFY COLUMN category ENUM('PROGRAMACAO', 'IA', 'FRONTEND', 'DADOS', 'INOVACAO', 'MARKETING', 'DESIGN', 'PROGRAMMING', 'AI', 'DATA', 'INNOVATION') NOT NULL;
UPDATE courses SET category = 'PROGRAMMING' WHERE category = 'PROGRAMACAO';
UPDATE courses SET category = 'AI' WHERE category = 'IA';
UPDATE courses SET category = 'DATA' WHERE category = 'DADOS';
UPDATE courses SET category = 'INNOVATION' WHERE category = 'INOVACAO';
ALTER TABLE courses MODIFY COLUMN category ENUM('PROGRAMMING', 'AI', 'FRONTEND', 'DATA', 'INNOVATION', 'MARKETING', 'DESIGN') NOT NULL;

-- topics.category: same steps
ALTER TABLE topics MODIFY COLUMN category ENUM('PROGRAMACAO', 'IA', 'FRONTEND', 'DADOS', 'INOVACAO', 'MARKETING', 'DESIGN', 'PROGRAMMING', 'AI', 'DATA', 'INNOVATION') NOT NULL;
UPDATE topics SET category = 'PROGRAMMING' WHERE category = 'PROGRAMACAO';
UPDATE topics SET category = 'AI' WHERE category = 'IA';
UPDATE topics SET category = 'DATA' WHERE category = 'DADOS';
UPDATE topics SET category = 'INNOVATION' WHERE category = 'INOVACAO';
ALTER TABLE topics MODIFY COLUMN category ENUM('PROGRAMMING', 'AI', 'FRONTEND', 'DATA', 'INNOVATION', 'MARKETING', 'DESIGN') NOT NULL;

-- topics.status: same steps
ALTER TABLE topics MODIFY COLUMN status ENUM('NAO_RESPONDIDO', 'RESPONDIDO', 'RESOLVIDO', 'UNANSWERED', 'ANSWERED', 'SOLVED') NOT NULL;
UPDATE topics SET status = 'UNANSWERED' WHERE status = 'NAO_RESPONDIDO';
UPDATE topics SET status = 'ANSWERED' WHERE status = 'RESPONDIDO';
UPDATE topics SET status = 'SOLVED' WHERE status = 'RESOLVIDO';
ALTER TABLE topics MODIFY COLUMN status ENUM('UNANSWERED', 'ANSWERED', 'SOLVED') NOT NULL;

-- roles.name is VARCHAR (migration V8), so only the values change
UPDATE roles SET name = 'STUDENT' WHERE name = 'ESTUDANTE';
UPDATE roles SET name = 'INSTRUCTOR' WHERE name = 'INSTRUTOR';
UPDATE roles SET name = 'MODERATOR' WHERE name = 'MODERADOR';
