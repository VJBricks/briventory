create schema if not exists "public";
create schema if not exists "private";
create extension if not exists unaccent;

create domain domain_revision as varchar(16);
create domain domain_name as varchar(1024);
create domain domain_password as varchar(1024);
create domain domain_email as varchar(1024);
create domain domain_url as varchar(4096);
create domain domain_color_component as smallint constraint domain_color_component_check check ((value >= 0) and (value <= 255));
create domain domain_alpha_component as real constraint domain_alpha_component_check check ((value >= (0)::double precision) and (value <= (1)::double precision));
create domain domain_token as varchar(64);
create domain domain_username as varchar(1024);
create domain domain_format_string as varchar(256);
create domain domain_dimension as double precision;

create table configuration (
    database_revision domain_revision not null
);

comment on column configuration.database_revision is 'The database revision follow the semantic versioning rules (https://semver.org).';

create unique index unique_configuration_single_row on configuration ((true));

insert into configuration(database_revision) values ('0.3.0');

create table color_source (
    id bigserial constraint pkey_color_source primary key,
    name domain_name not null,
    url domain_url  not null,
    constraint unique_color_source_name unique (name)
);

create table account (
    id bigserial constraint pk_account primary key,
    firstname domain_name not null,
    lastname domain_name not null,
    email domain_email not null,
    password domain_password not null,
    constraint unique_account_email unique (email)
);

create table administrator (
    id_account bigint not null
        constraint pk_administrator primary key
        constraint fk_administrator_to_account references account(id) on update restrict on delete cascade,
    constraint unique_administrator_id_account unique(id_account)
);

create table locked_account (
    id_account bigint not null
        constraint pk_locked_account primary key
        constraint fk_locked_account_to_account references account(id) on update restrict on delete cascade
);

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

create table color (
    id bigserial constraint pk_color primary key
);

create table rgba (
    id bigserial not null constraint pk_rgpa primary key,
    red domain_color_component not null,
    green domain_color_component not null,
    blue domain_color_component not null,
    alpha domain_alpha_component not null,
    constraint unique_rgba_on_components unique (red, green, blue, alpha)
);

create table color_info (
    id_color bigint not null constraint fk_color_info_to_color references color(id) on update restrict on delete restrict,
    id_color_source bigint not null constraint fk_color_info_to_color_source references color_source(id) on update restrict on delete restrict,
    id_rgba bigint not null constraint fk_color_info_to_rgba references rgba(id) on update restrict on delete restrict,
    name domain_name not null,
    color_id smallint not null,
    constraint pk_color_info primary key (id_color, id_color_source),
    constraint unique_color_info_on_color_source_and_rgba unique (id_color_source, id_rgba),
    constraint unique_color_info_on_color_source_and_color_id unique (id_color_source, color_id)
);

create unique index unique_color_info_on_color_source_and_name on color_info(id_color_source, upper(name));

create table account_color_source (
    id_account bigint
        constraint pk_account_color_source primary key
        constraint fk_account_color_source_to_account references account(id) on update restrict on delete cascade,
    id_color_source bigint not null
        constraint fk_account_color_source_to_color_source references color_source(id)
            on update restrict on delete restrict
);

create table bricklink_tokens (
    id_account bigint
        constraint pk_bricklink_tokens primary key
        constraint fk_bricklink_tokens_to_account references account(id) on update cascade on delete cascade,
    consumer_key domain_token not null,
    consumer_secret domain_token not null,
    token_value domain_token not null,
    token_secret domain_token not null,
    valid_until date default (now() + '1 year'::interval) not null
);

create table brickset_tokens (
    id_account bigint
        constraint pk_brickset_tokens primary key
        constraint fk_brickset_tokens_to_account references account(id) on update cascade on delete cascade,
    api_key domain_token not null,
    username domain_username not null,
    password domain_password not null,
    valid_until date default (now() + '1 year'::interval) not null
);

create table rebrickable_tokens (
    id_account bigint
        constraint pk_rebrickable_tokens primary key
        constraint fk_rebrickable_tokens_to_account references account(id) on update cascade on delete cascade,
    key domain_token not null,
    valid_until date default (now() + '1 year'::interval) not null
);

create table container_type (
    id bigserial constraint pk_container_type primary key,
    name domain_name not null,
    min_lockers smallint not null,
    max_lockers smallint not null,
    number_formatting domain_format_string default '%d'::character varying not null,
    constraint check_container_type_lockers check (min_lockers between 1 and max_lockers)
);

create type item_type as enum (
    'set', 'part', 'minifigure', 'book', 'gear', 'catalog', 'instruction', 'original_box', 'unsorted_lot',
    'stickers_sheet', 'stickered_assembly', 'decorated_assembly');

create table allowed_item_types (
    id_container_type bigint not null constraint fk_allowed_item_types_to_container_type references container_type(id) on update restrict on delete restrict,
    item_type item_type not null,
    constraint pk_allowed_item_types primary key (id_container_type, item_type)
);

create table container (
    id bigserial constraint pk_container primary key,
    id_container_type bigint not null constraint fk_container_to_container_type references container_type on update restrict on delete restrict
);

create table private_container (
    id_container bigint
        constraint pk_private_container primary key
        constraint fk_private_container_to_container references container(id) on update cascade on delete cascade,
    id_account bigint not null constraint fk_private_container_to_account references account(id) on update restrict on delete restrict
);

create table shared_container (
    id_container bigint
        constraint pk_shared_container primary key
        constraint fk_shared_container_to_container references container(id) on update cascade on delete cascade
);

create table locker_size (
    id bigserial constraint pk_locker_size primary key,
    name domain_name not null,
    length domain_dimension not null,
    width domain_dimension not null,
    height domain_dimension not null,
    constraint unique_dimension_on_dimensions unique (length, width, height)
);

create table locker (
    id bigserial constraint pk_locker primary key,
    id_locker_size bigint not null constraint fk_locker_to_locker_size references locker_size(id) on update restrict on delete restrict,
    id_container bigint not null constraint fk_locker_to_container references container(id) on update restrict on delete restrict,
    position smallint not null constraint check_locker_position check (position >= 0),
    constraint unique_locker_on_container_and_position unique (id_container, position) deferrable initially deferred
);

create function trgfunc_check_inheritance_group() returns trigger language plpgsql as
$$
/*
 * Checks that a parent row has the number of children its inheritance group allows. Called by deferred constraint
 * triggers, on the parent (after insert) and on every child of the group (after insert, update of the key, delete).
 *
 * Arguments of the trigger:
 *   0      the constraint: 'coverage' (1..n), 'disjunction' (0..1) or 'partition' (exactly 1);
 *   1      the parent table;
 *   2      the key column of the parent;
 *   3..n   the children of the group, as 'table:column', the column being the foreign key to the parent key.
 *
 * A parent row that no longer exists is accepted: it was deleted, its children with it (ON DELETE CASCADE).
 * The parent row is locked (FOR NO KEY UPDATE) before counting, so that two concurrent transactions adding a child to
 * the same parent are serialised: the second one counts the child committed by the first.
 * A violation raises check_violation, with the name of the trigger as constraint.
 */
declare
    group_constraint constant text := tg_argv[0];
    parent_table constant text := tg_argv[1];
    parent_key constant text := tg_argv[2];
    -- The keys of the parent rows to check: the parent row itself, or the old and new parents of a child row.
    parent_keys text[] := array[]::text[];
    parent_key_value text;
    child text;
    child_count integer;
    parent_exists boolean;
    has_child boolean;
    i integer;
begin
    if group_constraint not in ('coverage', 'disjunction', 'partition') then
        raise exception 'trgfunc_check_inheritance_group: unknown constraint %', group_constraint;
    end if;

    if tg_table_name = parent_table then
        parent_keys := array[to_jsonb(new) ->> parent_key];
    else
        -- The foreign key column of the child table that fired the trigger.
        for i in 3 .. tg_nargs - 1 loop
            if split_part(tg_argv[i], ':', 1) = tg_table_name then
                if tg_op in ('UPDATE', 'DELETE') then
                    parent_keys := parent_keys || (to_jsonb(old) ->> split_part(tg_argv[i], ':', 2));
                end if;
                if tg_op in ('INSERT', 'UPDATE') then
                    parent_keys := parent_keys || (to_jsonb(new) ->> split_part(tg_argv[i], ':', 2));
                end if;
            end if;
        end loop;
    end if;

    foreach parent_key_value in array parent_keys loop
        continue when parent_key_value is null;

        -- %L: the key is given as an untyped literal, coerced to the type of the column (indexes used).
        execute format('select true from %I where %I = %L for no key update',
                       parent_table, parent_key, parent_key_value)
            into parent_exists;
        continue when parent_exists is null; -- the parent was deleted

        child_count := 0;
        for i in 3 .. tg_nargs - 1 loop
            child := tg_argv[i];
            execute format('select exists(select from %I where %I = %L)',
                           split_part(child, ':', 1), split_part(child, ':', 2), parent_key_value)
                into has_child;
            if has_child then
                child_count := child_count + 1;
            end if;
        end loop;

        if (group_constraint = 'coverage' and child_count < 1)
            or (group_constraint = 'disjunction' and child_count > 1)
            or (group_constraint = 'partition' and child_count <> 1) then
            raise exception using
                errcode = 'check_violation',
                constraint = tg_name,
                message = format('%s: %s %s = %s has %s child(ren) in the group, %s violated',
                                 tg_name, parent_table, parent_key, parent_key_value, child_count, group_constraint);
        end if;
    end loop;

    return null; -- the result of an AFTER trigger is ignored
end;
$$;

comment on function trgfunc_check_inheritance_group() is
    'Generic check of an inheritance group (coverage, disjunction, partition), for deferred constraint triggers.';

/*
 * The partition {private_container, shared_container} of container: a container is exactly one of them.
 */
create constraint trigger trg_inheritance_group_container_kind
    after insert on container
    deferrable initially deferred
    for each row
execute function trgfunc_check_inheritance_group(
    'partition', 'container', 'id', 'private_container:id_container', 'shared_container:id_container');

create constraint trigger trg_inheritance_group_container_kind
    after insert or update of id_container or delete on private_container
    deferrable initially deferred
    for each row
execute function trgfunc_check_inheritance_group(
    'partition', 'container', 'id', 'private_container:id_container', 'shared_container:id_container');

create constraint trigger trg_inheritance_group_container_kind
    after insert or update of id_container or delete on shared_container
    deferrable initially deferred
    for each row
execute function trgfunc_check_inheritance_group(
    'partition', 'container', 'id', 'private_container:id_container', 'shared_container:id_container');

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
