-- Sample database for DBTest. The users match the practice site's login users.
-- Safe to run more than once: it drops and re-creates everything.

DROP TABLE IF EXISTS enrollments;
DROP TABLE IF EXISTS courses;
DROP TABLE IF EXISTS users;

CREATE TABLE users (
    id        INT          PRIMARY KEY,
    username  VARCHAR(50)  NOT NULL UNIQUE,
    full_name VARCHAR(100) NOT NULL,
    role      VARCHAR(20)  NOT NULL,
    locked    BOOLEAN      NOT NULL DEFAULT FALSE,
    email     VARCHAR(100)            -- may be NULL
);

CREATE TABLE courses (
    id    INT          PRIMARY KEY,
    title VARCHAR(100) NOT NULL,
    price DECIMAL(8,2) NOT NULL
);

CREATE TABLE enrollments (
    user_id     INT  NOT NULL REFERENCES users(id),
    course_id   INT  NOT NULL REFERENCES courses(id),
    enrolled_on DATE NOT NULL,
    progress    INT  NOT NULL,           -- percent complete
    PRIMARY KEY (user_id, course_id)
);

INSERT INTO users (id, username, full_name, role, locked, email) VALUES
    (1, 'admin',   'Admin',   'Admin',   FALSE, 'admin@practice.test'),
    (2, 'student', 'Student', 'Learner', FALSE, 'student@practice.test'),
    (3, 'locked',  'Locked',  'Learner', TRUE,  NULL),
    (4, 'slow',    'Slow',    'Learner', FALSE, 'slow@practice.test');

INSERT INTO courses (id, title, price) VALUES
    (1, 'Playwright with Java', 49.99),
    (2, 'Cucumber BDD',         39.99),
    (3, 'API Testing',          29.99);

INSERT INTO enrollments (user_id, course_id, enrolled_on, progress) VALUES
    (1, 1, DATE '2026-01-10', 100),
    (2, 1, DATE '2026-02-01',  80),
    (2, 2, DATE '2026-03-15',  40),
    (4, 3, DATE '2026-04-20',   0);
