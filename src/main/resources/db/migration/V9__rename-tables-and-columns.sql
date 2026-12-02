ALTER TABLE topicos DROP FOREIGN KEY fk_curso;
ALTER TABLE topicos DROP FOREIGN KEY fk_autor_topico;
ALTER TABLE respostas DROP FOREIGN KEY fk_topico;
ALTER TABLE usuarios_perfis DROP FOREIGN KEY USUARIOS_PERFIS_FK_USUARIO;
ALTER TABLE usuarios_perfis DROP FOREIGN KEY USUARIOS_PERFIS_FK_PERFIL;

RENAME TABLE cursos TO courses,
             topicos TO topics,
             respostas TO replies,
             usuarios TO users,
             perfis TO roles,
             usuarios_perfis TO users_roles;

ALTER TABLE courses
    RENAME COLUMN nome TO name,
    RENAME COLUMN categoria TO category;

ALTER TABLE topics
    RENAME COLUMN titulo TO title,
    RENAME COLUMN mensagem TO message,
    RENAME COLUMN categoria TO category,
    RENAME COLUMN data_criacao TO created_at,
    RENAME COLUMN aberto TO open,
    RENAME COLUMN quantidade_respostas TO reply_count,
    RENAME COLUMN curso_id TO course_id,
    RENAME COLUMN autor_id TO author_id;

ALTER TABLE replies
    RENAME COLUMN mensagem TO message,
    RENAME COLUMN autor TO author,
    RENAME COLUMN data_criacao TO created_at,
    RENAME COLUMN solucao TO solution,
    RENAME COLUMN topico_id TO topic_id;

ALTER TABLE users
    RENAME COLUMN senha TO password,
    RENAME COLUMN biografia TO biography,
    RENAME COLUMN nome_completo TO full_name,
    RENAME COLUMN nome_usuario TO nickname,
    RENAME COLUMN mini_biografia TO short_biography,
    RENAME COLUMN verificado TO verified,
    RENAME COLUMN token TO verification_token,
    RENAME COLUMN expiracao_token TO verification_token_expires_at,
    RENAME COLUMN ativo TO active;

ALTER TABLE roles
    RENAME COLUMN nome TO name;

ALTER TABLE users_roles
    RENAME COLUMN usuario_id TO user_id,
    RENAME COLUMN perfil_id TO role_id;

ALTER TABLE topics
    ADD CONSTRAINT fk_topic_course FOREIGN KEY (course_id) REFERENCES courses(id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_topic_author FOREIGN KEY (author_id) REFERENCES users(id) ON DELETE CASCADE;

ALTER TABLE replies
    ADD CONSTRAINT fk_reply_topic FOREIGN KEY (topic_id) REFERENCES topics(id) ON DELETE CASCADE;

ALTER TABLE users_roles
    ADD CONSTRAINT fk_users_roles_user FOREIGN KEY (user_id) REFERENCES users(id),
    ADD CONSTRAINT fk_users_roles_role FOREIGN KEY (role_id) REFERENCES roles(id);
