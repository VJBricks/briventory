-- Upgrades a database of Briventory from the schema 0.2.0 to the schema 0.3.0.
--
-- * configuration holds a single row;
-- * the table constants leaves the database: its values are an enum of the application;
-- * the tables item_type and item_sub_type become the enum item_type of PostgreSQL, the attributes of each type (name,
--   code, unit, base type) an enum of the application;
-- * a colour has a single identifier per source (color_info);
-- * a container type holds 1 <= min_lockers <= max_lockers lockers, and every container holds that many;
-- * a container always has a type, a private container always has an account;
-- * a locker always belongs to a container (locker.id_container, locker.position), which replaces the table
--   container_composition, and always has a size;
-- * the source of colours an account prefers moves to the deported attribute account_color_source; an account without
--   one uses the default source of the configuration of the application;
-- * the check of the active administrator becomes deferred, and covers the updates;
-- * every table, every column of non-obvious meaning and every trigger is commented.
--
-- The patch stops, and changes nothing, when the data of the database break one of the new constraints.
begin;

-- *********************************************************************************************************************
-- Data the new constraints refuse
-- *********************************************************************************************************************
do $$
begin
    if (select count(*) from configuration) <> 1 then
        raise exception 'configuration must hold exactly one row';
    end if;
    if exists(select from container where id_container_type is null) then
        raise exception 'a container has no type: give one to every container first';
    end if;
    if exists(select from private_container where id_account is null) then
        raise exception 'a private container has no account: give one to every private container first';
    end if;
    if exists(select from locker where id_locker_size is null) then
        raise exception 'a locker has no size: give one to every locker first';
    end if;
    if exists(select from locker left join container_composition on locker.id = container_composition.id_locker
              where container_composition.id_locker is null) then
        raise exception 'a locker belongs to no container: place it in a container or delete it first';
    end if;
    if exists(select from container_composition group by id_container, position having count(*) > 1) then
        raise exception 'two lockers of a container share a position: renumber them first';
    end if;
    if exists(select from container_composition where position < 0) then
        raise exception 'a locker has a negative position: renumber the lockers first';
    end if;
    if exists(select from container_type where min_lockers < 1 or max_lockers < min_lockers) then
        raise exception 'a container type does not satisfy 1 <= min_lockers <= max_lockers: correct it first';
    end if;
    if exists(select from container
                  join container_type on container.id_container_type = container_type.id
              where (select count(*) from container_composition
                     where container_composition.id_container = container.id)
                    not between container_type.min_lockers and container_type.max_lockers) then
        raise exception 'a container does not hold between min_lockers and max_lockers lockers: correct it first';
    end if;
    if exists(select from color_info group by id_color_source, color_id having count(*) > 1) then
        raise exception 'two colours of a source share an identifier (color_info.color_id): correct them first';
    end if;
end;
$$;

-- *********************************************************************************************************************
-- Configuration and constants
-- *********************************************************************************************************************
create unique index unique_configuration_single_row on configuration ((true));
update configuration set database_revision = '0.3.0';
drop table constants;

-- *********************************************************************************************************************
-- Types of items
-- *********************************************************************************************************************
alter table allowed_item_types
    add column item_type_label text;
update allowed_item_types
set item_type_label = case id_item_type
                          when 1 then 'set'
                          when 2 then 'part'
                          when 3 then 'minifigure'
                          when 4 then 'book'
                          when 5 then 'gear'
                          when 6 then 'catalog'
                          when 7 then 'instruction'
                          when 8 then 'original_box'
                          when 9 then 'unsorted_lot'
                          when 10 then 'stickers_sheet'
                          when 11 then 'stickered_assembly'
                          when 12 then 'decorated_assembly'
                      end;
alter table allowed_item_types
    drop constraint pk_allowed_item_types,
    drop column id_item_type;
drop table item_sub_type;
drop table item_type;

create type item_type as enum (
    'set', 'part', 'minifigure', 'book', 'gear', 'catalog', 'instruction', 'original_box', 'unsorted_lot',
    'stickers_sheet', 'stickered_assembly', 'decorated_assembly');

alter table allowed_item_types
    alter column item_type_label type item_type using item_type_label::item_type;
alter table allowed_item_types
    rename column item_type_label to item_type;
alter table allowed_item_types
    alter column id_container_type set not null,
    alter column item_type set not null,
    add constraint pk_allowed_item_types primary key (id_container_type, item_type);

-- *********************************************************************************************************************
-- Colours
-- *********************************************************************************************************************
alter table color_source
    add constraint unique_color_source_name unique (name);
alter table color_info
    add constraint unique_color_info_on_color_source_and_color_id unique (id_color_source, color_id);

create table account_color_source (
    id_account bigint
        constraint pk_account_color_source primary key
        constraint fk_account_color_source_to_account references account(id) on update restrict on delete cascade,
    id_color_source bigint not null
        constraint fk_account_color_source_to_color_source references color_source(id)
            on update restrict on delete restrict
);
insert into account_color_source (id_account, id_color_source)
select id, id_color_source
from account
where id_color_source is not null;
alter table account
    drop column id_color_source;

-- *********************************************************************************************************************
-- Containers and lockers
-- *********************************************************************************************************************
alter table container_type
    add constraint check_container_type_lockers check (min_lockers between 1 and max_lockers);
alter table container
    alter column id_container_type set not null;
alter table private_container
    alter column id_account set not null;

alter table locker
    add column id_container bigint,
    add column position smallint;
update locker
set id_container = container_composition.id_container,
    position = container_composition.position
from container_composition
where container_composition.id_locker = locker.id;
drop table container_composition;
alter table locker
    alter column id_container set not null,
    alter column position set not null,
    alter column id_locker_size set not null,
    drop constraint fk_locker_to_container,
    add constraint fk_locker_to_locker_size foreign key (id_locker_size) references locker_size(id)
        on update restrict on delete restrict,
    add constraint fk_locker_to_container foreign key (id_container) references container(id)
        on update restrict on delete restrict,
    add constraint check_locker_position check (position >= 0),
    add constraint unique_locker_on_container_and_position unique (id_container, position)
        deferrable initially deferred;

create function trgfunc_check_container_lockers() returns trigger language plpgsql as
$$
/*
 * Checks that every container concerned by the row that fired the trigger holds between the min_lockers and the
 * max_lockers of its type. Called by deferred constraint triggers, on container (after insert, update of the type), on
 * locker (after insert, update of the container, delete) and on container_type (after update of the bounds).
 *
 * A container that no longer exists is accepted: it was deleted, its lockers before it.
 * The container is locked (FOR NO KEY UPDATE) before counting, so that two concurrent transactions changing the
 * lockers of the same container are serialised.
 * A violation raises check_violation, with the name of the trigger as constraint.
 */
declare
    container_ids bigint[] := array[]::bigint[];
    container_id bigint;
    minimum smallint;
    maximum smallint;
    locker_count integer;
begin
    if tg_table_name = 'container' then
        container_ids := array[new.id];
    elsif tg_table_name = 'container_type' then
        select coalesce(array_agg(id), array[]::bigint[]) from container where id_container_type = new.id
            into container_ids;
    else
        if tg_op in ('UPDATE', 'DELETE') then
            container_ids := container_ids || old.id_container;
        end if;
        if tg_op in ('INSERT', 'UPDATE') then
            container_ids := container_ids || new.id_container;
        end if;
    end if;

    foreach container_id in array container_ids loop
        select container_type.min_lockers, container_type.max_lockers
        from container
            join container_type on container.id_container_type = container_type.id
        where container.id = container_id
        for no key update of container
        into minimum, maximum;
        continue when not found; -- the container was deleted

        select count(*) from locker where id_container = container_id into locker_count;
        if locker_count not between minimum and maximum then
            raise exception using
                errcode = 'check_violation',
                constraint = tg_name,
                message = format('%s: container id = %s holds %s locker(s), its type allows %s to %s',
                                 tg_name, container_id, locker_count, minimum, maximum);
        end if;
    end loop;

    return null; -- the result of an AFTER trigger is ignored
end;
$$;

comment on function trgfunc_check_container_lockers() is
    'Checks that a container holds between the min_lockers and the max_lockers of its type, for deferred constraint triggers.';

create constraint trigger trg_container_lockers
    after insert or update of id_container_type on container
    deferrable initially deferred
    for each row
execute function trgfunc_check_container_lockers();

create constraint trigger trg_container_lockers
    after insert or update of id_container or delete on locker
    deferrable initially deferred
    for each row
execute function trgfunc_check_container_lockers();

create constraint trigger trg_container_lockers
    after update of min_lockers, max_lockers on container_type
    deferrable initially deferred
    for each row
execute function trgfunc_check_container_lockers();

-- *********************************************************************************************************************
-- Administrators
-- *********************************************************************************************************************
drop trigger trg_has_administrator_on_locked_account on locked_account;
drop trigger trg_has_administrator_on_locked_account on administrator;
drop function private.trgfunc_has_administrator();

create function private.trgfunc_has_administrator() returns trigger language plpgsql as
$$
/*
 * Checks that at least one administrator is not locked. Called by deferred constraint triggers on administrator (after
 * delete, update of the account) and on locked_account (after insert, update of the account), so that the check runs
 * at the commit, once every change of the transaction is made.
 * A violation raises check_violation, with the name of the trigger as constraint.
 */
begin
    if not exists(select
                  from administrator
                      left join locked_account on administrator.id_account = locked_account.id_account
                  where locked_account.id_account is null) then
        raise exception using
            errcode = 'check_violation',
            constraint = tg_name,
            message = format('%s: at least one administrator must not be locked', tg_name);
    end if;
    return null; -- the result of an AFTER trigger is ignored
end;
$$;

comment on function private.trgfunc_has_administrator() is
    'Checks that at least one administrator is not locked, for deferred constraint triggers.';

create constraint trigger trg_has_administrator
    after delete or update of id_account on administrator
    deferrable initially deferred
    for each row
execute function private.trgfunc_has_administrator();

create constraint trigger trg_has_administrator
    after insert or update of id_account on locked_account
    deferrable initially deferred
    for each row
execute function private.trgfunc_has_administrator();

-- *********************************************************************************************************************
-- Comments
-- *********************************************************************************************************************
comment on table configuration is 'The configuration of the database: a single row (unique_configuration_single_row).';
comment on table color_source is
    'A source of information on colours and items (BrickLink, Rebrickable...). The default source of the application is set in its configuration (briventory.colors.default-source, by name); an account may prefer another one (account_color_source).';
comment on column color_source.name is 'The name of the source, unique: the configuration of the application names its default source with it.';
comment on column color_source.url is 'The address of the site of the source.';
comment on table account is 'An account of a user of Briventory.';
comment on column account.password is 'The password, hashed with bcrypt: never stored in clear, nor encrypted.';
comment on table account_color_source is
    'Deported attribute of account: the source of colours the account prefers. An account without a row here uses the default source of the configuration of the application.';
comment on table administrator is 'Deported attribute of account: the account administers Briventory. At least one administrator is never locked (trg_has_administrator).';
comment on table locked_account is 'Deported attribute of account: the account is locked and cannot sign in.';
comment on table color is 'A colour, known through the colour information of one or more sources (color_info).';
comment on table rgba is 'A colour as its red, green, blue and alpha components, unique.';
comment on table color_info is
    'A colour as a source knows it: its name and its identifier in the source, each unique per source, and its components.';
comment on column color_info.color_id is 'The identifier of the colour in the source (e.g. 5 for Red at BrickLink).';
comment on table bricklink_tokens is 'Deported attribute of account: the credentials of the account at BrickLink.';
comment on table brickset_tokens is 'Deported attribute of account: the credentials of the account at BrickSet.';
comment on table rebrickable_tokens is 'Deported attribute of account: the credentials of the account at Rebrickable.';
comment on type item_type is
    'The type of an item, as BrickLink classifies them. Its attributes (name, code, unit of its dimensions, base type) are an enum of the application.';
comment on table container_type is 'A type of container (a cabinet of drawers, a box...): the number of lockers its containers hold, the format of their number, the types of items they accept.';
comment on column container_type.min_lockers is 'The smallest number of lockers of a container of this type, at least 1.';
comment on column container_type.max_lockers is 'The largest number of lockers of a container of this type, at least min_lockers.';
comment on column container_type.number_formatting is
    'The format of the number of a container, a format string of Java; the number itself is the rank of the container among those of its type, computed, never stored.';
comment on table allowed_item_types is 'The types of items the containers of a type accept.';
comment on table container is
    'A physical piece of storage (a cabinet of drawers, a box...), of a type, holding between min_lockers and max_lockers lockers (trg_container_lockers). Abstract: exactly one of private_container and shared_container (partition kind, trg_inheritance_group_container_kind).';
comment on column container.id_container_type is
    'The type of the container, always given; an emptied container keeps its type until another one is given to it.';
comment on table private_container is
    'Subtype of container: only the account given may use the parts it holds. Selling parts is a matter of the sellable lots, not of the kind of container.';
comment on column private_container.id_account is 'The only account that may use the parts of the container.';
comment on table shared_container is 'Subtype of container: every account may use the parts it holds.';
comment on table locker_size is 'A size of locker, unique by its dimensions, in studs.';
comment on table locker is 'A compartment of a container (a drawer, a box...), of a size. A locker never exists without its container.';
comment on column locker.id_container is 'The container of the locker, which it never leaves: a container is deleted after its lockers.';
comment on column locker.position is 'The position of the locker in its container, from 0, unique per container (checked at the commit, so that lockers can swap positions).';
comment on trigger trg_container_lockers on container is 'A container holds between the min_lockers and the max_lockers of its type: checked when it is created or changes type.';
comment on trigger trg_container_lockers on locker is 'A container holds between the min_lockers and the max_lockers of its type: checked when a locker is added, moved or removed.';
comment on trigger trg_container_lockers on container_type is 'A container holds between the min_lockers and the max_lockers of its type: checked when the bounds of the type change.';
comment on trigger trg_has_administrator on administrator is 'At least one administrator is not locked: checked when an administrator is removed or changed.';
comment on trigger trg_has_administrator on locked_account is 'At least one administrator is not locked: checked when an account is locked.';
comment on trigger trg_inheritance_group_container_kind on container is 'Partition kind of container: a container is exactly one of private_container and shared_container.';
comment on trigger trg_inheritance_group_container_kind on private_container is 'Partition kind of container: a container is exactly one of private_container and shared_container.';
comment on trigger trg_inheritance_group_container_kind on shared_container is 'Partition kind of container: a container is exactly one of private_container and shared_container.';

commit;
