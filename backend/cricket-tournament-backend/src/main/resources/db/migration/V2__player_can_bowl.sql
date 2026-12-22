-- Batters and wicket keepers may be marked as able to bowl; bowlers and all rounders always can.
ALTER TABLE players ADD COLUMN can_bowl BOOLEAN DEFAULT FALSE NOT NULL;
