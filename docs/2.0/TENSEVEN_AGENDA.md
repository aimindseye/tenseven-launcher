# Sharing Personal and Work events and tasks (TenSeven agenda)

TenSeven Calendar and TenSeven Tasks share the owner's events and tasks due, from both the Personal and the Work
profile, with other TenSeven apps. Cosgrove (`aimindseye/tenseven-cosgrove`) uses them to answer "how does my evening
look?". Cosgrove carries the same contract in its `docs/TENSEVEN_AGENDA.md`; keep the two in step.

## How it works

```
Work profile                            Personal profile
TenSeven Calendar (Work copy)  ----->   TenSeven Calendar (Personal copy)  ----->  Cosgrove
TenSeven Tasks    (Work copy)  ----->   TenSeven Tasks    (Personal copy)  ----->  Cosgrove
        connected work & personal apps           read-only provider, READ_AGENDA
```

- **Between the copies:** each app's Personal copy binds its own Work copy's service (`WorkAgendaService`, not
  exported) with `Context.bindServiceAsUser`, which Android allows to the same app across profiles once it holds
  `INTERACT_ACROSS_PROFILES`. The service answers only callers with the same app id. Code: `design/.../agenda/`.
- **Who allows it:** TenSeven Spaces lists the app as connected (on by default), the app requests
  `INTERACT_ACROSS_PROFILES`, and the owner allows it once: TenSeven Calendar > Settings > **Work calendar · Connect**,
  or Android Settings > Connected work & personal apps (the only way for TenSeven Tasks for now). Without all three,
  the Personal copy shares its own items only.
- **The Work copy reads its own data:** TenSeven Calendar in Work needs Calendar access granted in Work (open the Work
  copy once) and uses the calendars picked there. TenSeven Tasks in Work shares its own tasks.
- **To other apps:** a read-only provider in each Personal copy, guarded by
  `io.github.aimindseye.tenseven.permission.READ_AGENDA` (`signature`). Every app that serves or reads it declares
  it, and all must be signed with the same TenSeven release key. Writes are refused.

## Calendar: events

`content://io.github.aimindseye.tenseven.calendar.agenda/events?from=<ms>&to=<ms>` (debug builds:
`io.github.aimindseye.tenseven.calendar.debug.agenda`)

Events overlapping the window (epoch ms, `from` included, `to` not, at most 62 days, at most 200 rows), in start
order, from the calendars picked in Calendars & accounts.

| Column | Type | Meaning |
| --- | --- | --- |
| `title` | TEXT | Event title |
| `begin` | INTEGER | Start, epoch ms |
| `end` | INTEGER | End, epoch ms |
| `all_day` | INTEGER | 1 for an all-day event |
| `space` | TEXT | `personal` or `work` |

## Tasks: tasks due

`content://io.github.aimindseye.tenseven.tasks.agenda/tasks?from=<ms>&to=<ms>`

Open tasks due in the window, Personal and Work.

| Column | Type | Meaning |
| --- | --- | --- |
| `title` | TEXT | Task title |
| `due` | INTEGER | Due time, epoch ms |
| `has_time` | INTEGER | Always 1 (TenSeven Tasks keeps a time with every due date) |
| `space` | TEXT | `personal` or `work` |

## Not covered yet

TenSeven Notes; a Connect option inside TenSeven Tasks; device testing (needs a phone with a TenSeven Spaces Work
profile and both copies installed).
