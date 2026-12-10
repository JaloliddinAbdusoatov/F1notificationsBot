ALTER TABLE users
    ADD COLUMN language varchar(2) NOT NULL DEFAULT 'en',
    ADD CONSTRAINT users_language_check CHECK (language IN ('uz', 'ru', 'en'));
