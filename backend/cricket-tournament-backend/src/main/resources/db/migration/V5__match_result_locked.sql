-- Once the scorer closes a finished match (or saves its player of the match) the result is locked:
-- from then on no ball can be undone.
alter table matches add column result_locked boolean default false not null;
