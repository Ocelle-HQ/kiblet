-- The words by which a rule is found, and those that were sent beside a proposal.

-- As in 0001, only added to. position: the place in the list that was sent.
CREATE TABLE version_search_word (
    version TEXT NOT NULL REFERENCES version (id),
    position INTEGER NOT NULL,
    word TEXT NOT NULL,
    PRIMARY KEY (version, position)
) STRICT, WITHOUT ROWID;
CREATE TRIGGER version_search_word_no_update BEFORE UPDATE ON version_search_word
BEGIN SELECT RAISE(ABORT, 'version_search_word: a row is never changed'); END;
CREATE TRIGGER version_search_word_no_delete BEFORE DELETE ON version_search_word
BEGIN SELECT RAISE(ABORT, 'version_search_word: a row is never deleted'); END;
CREATE TRIGGER version_search_word_no_replace BEFORE INSERT ON version_search_word
WHEN EXISTS (SELECT 1 FROM version_search_word WHERE version = NEW.version AND position = NEW.position)
BEGIN SELECT RAISE(ABORT, 'version_search_word: a row is never replaced'); END;

-- From what the index finds to the rule, without a look at the rest of the row.
CREATE INDEX proposal_by_seq ON proposal (seq, rule, reach);

-- A copy, not history: its rows go, and it can be made again from the other tables. Each word stands in it with the one
-- who may find by it, so that a question reads nothing of others. Only the program can make the words, so it fills this
-- table after this file has run. SearchIndex says what the words and the row numbers are.
CREATE VIRTUAL TABLE search USING fts5(
    words, content='', contentless_delete=1, detail=none, tokenize="ascii tokenchars '+#_-'"
);
