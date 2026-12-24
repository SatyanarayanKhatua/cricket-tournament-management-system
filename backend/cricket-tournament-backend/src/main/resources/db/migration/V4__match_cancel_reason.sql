-- Why a match was abandoned, and which administrator authorised it.
alter table matches add column cancel_reason varchar(200);
alter table matches add column cancelled_by varchar(50);
