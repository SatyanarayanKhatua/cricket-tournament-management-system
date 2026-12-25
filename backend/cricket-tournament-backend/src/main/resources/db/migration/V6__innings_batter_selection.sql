-- A wicket can now be recorded before the next batter is known. The innings then waits,
-- with one end empty, until the scorer picks the incoming batter.
alter table innings add column batter_selection_required boolean default false not null;
