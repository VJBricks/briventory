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

create table constants (
    stud_to_mm_factor smallint default 8,
    cm_to_mm_factor smallint default 10,
    stud_height_mm float default 1.7
);

comment on column constants.stud_to_mm_factor is 'The factor to convert a stud dimension to millimeter.';
comment on column constants.cm_to_mm_factor is 'The factor to convert a centimeter dimension to millimeter.';
comment on column constants.stud_height_mm is 'The height of a stud in millimeter.';

create table configuration (
    database_revision domain_revision not null
);

comment on column configuration.database_revision is 'The database revision follow the semantic versioning rules (https://semver.org).';

insert into configuration(database_revision) values ('0.2.0');

create table color_source (
    id bigserial constraint pkey_color_source primary key,
    name domain_name not null,
    url domain_url  not null
);

create table account (
    id bigserial constraint pk_account primary key,
    id_color_source bigint constraint fk_account_to_color_source references color_source(id) on update restrict on delete restrict,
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
declare
    hasAdmin boolean;
    idAccount bigint;
begin

    select id_account
    from coalesce(new, old)
    into idaccount;

    select exists(
        select *
        from administrator
            left join locked_account on administrator.id_account = locked_account.id_account
        where
            administrator.id_account != idAccount and
            locked_account.id_account is null)
    into hasAdmin;

    if hasAdmin then
        return coalesce(new, old);
    end if;

    raise exception 'Must have at least 1 non-locked admin';
end;
$$;

create trigger trg_has_administrator_on_locked_account
    after insert ON locked_account
    for each row
execute procedure private.trgfunc_has_administrator();

create trigger trg_has_administrator_on_locked_account
    after delete ON administrator
    for each row
execute procedure private.trgfunc_has_administrator();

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
    constraint unique_color_info_on_color_source_and_rgba unique (id_color_source, id_rgba)
);

create unique index unique_color_info_on_color_source_and_name on color_info(id_color_source, upper(name));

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
    number_formatting domain_format_string default '%d'::character varying not null
);

create table item_type (
    id bigint constraint pk_item_type primary key,
    name domain_name not null,
    code char not null,
    dimension_in_stud boolean not null default true,
    constraint unique_item_type_on_code unique(code)
);
comment on table item_type is 'item_type is considered as a table of constants, there is not sequence.';

create table item_sub_type (
    id_base_item_type bigint not null,
    id_sub_item_type bigint not null,
    constraint pk_item_sub_type primary key (id_base_item_type, id_sub_item_type)
);

insert into item_type (id, name, code, dimension_in_stud) values (1, 'Set', 'S', false);
insert into item_type (id, name, code, dimension_in_stud) values (2, 'Part', 'P', true);
insert into item_type (id, name, code, dimension_in_stud) values (3, 'Minifigure', 'M', false);
insert into item_type (id, name, code, dimension_in_stud) values (4, 'Book', 'B', false);
insert into item_type (id, name, code, dimension_in_stud) values (5, 'Gear', 'G', false);
insert into item_type (id, name, code, dimension_in_stud) values (6, 'Catalog', 'C', false);
insert into item_type (id, name, code, dimension_in_stud) values (7, 'Instruction', 'I', false);
insert into item_type (id, name, code, dimension_in_stud) values (8, 'Original Box', 'O', false);
insert into item_type (id, name, code, dimension_in_stud) values (9, 'Unsorted Lot', 'U', false);

insert into item_type (id, name, code, dimension_in_stud) values (10, 'Stickers Sheet', 'K', false);
insert into item_sub_type (id_base_item_type, id_sub_item_type) values (2, 10);

insert into item_type (id, name, code, dimension_in_stud) values (11, 'Stickered Assembly', 'A', true);
insert into item_sub_type (id_base_item_type, id_sub_item_type) values (2, 11);

insert into item_type (id, name, code, dimension_in_stud) values (12, 'Decorated Assembly', 'D', true);
insert into item_sub_type (id_base_item_type, id_sub_item_type) values (2, 12);

create table allowed_item_types (
    id_container_type bigint constraint fk_allowed_item_types_to_container_type references container_type(id) on update restrict on delete restrict,
    id_item_type bigint constraint fk_allowed_item_types_to_item_type references item_type(id) on update restrict on delete restrict,
    constraint pk_allowed_item_types primary key (id_container_type, id_item_type)
);

create table container (
    id bigserial constraint pk_container primary key,
    id_container_type bigint constraint fk_container_to_container_type references container_type on update restrict on delete restrict
);

create table private_container (
    id_container bigint
        constraint pk_private_container primary key
        constraint fk_private_container_to_container references container(id) on update cascade on delete cascade,
    id_account bigint constraint fk_private_container_to_account references account(id) on update restrict on delete restrict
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
    id_locker_size bigint constraint fk_locker_to_container references locker_size on update restrict on delete restrict
);

create table container_composition (
    id_container bigint constraint fk_container_composition_to_container references container on update restrict on delete restrict,
    id_locker bigint constraint fk_container_composition_to_locker references locker on update restrict on delete restrict,
    position smallint default 0 not null,
    constraint pk_container_composition primary key (id_container, id_locker),
    constraint unique_container_composition_on_locker unique(id_locker)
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
