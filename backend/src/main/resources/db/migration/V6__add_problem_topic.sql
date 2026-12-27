ALTER TABLE problems
    ADD COLUMN topic VARCHAR(50) NOT NULL DEFAULT 'Fundamentals' AFTER difficulty;

UPDATE problems SET topic = 'Fundamentals' WHERE id = 1;
UPDATE problems SET topic = 'Mathematics'  WHERE id IN (2, 3, 4);
UPDATE problems SET topic = 'Strings'      WHERE id = 5;
