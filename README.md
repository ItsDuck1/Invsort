# InvSort

[![Plugin Build](https://github.com/ItsDuck1/Invsort/actions/workflows/build.yml/badge.svg)](https://github.com/ItsDuck1/Invsort/actions/workflows/build.yml)

A [ZenithProxy](https://github.com/rfresh2/ZenithProxy) plugin that automatically keeps your bot's inventory sorted into a layout you define, and throws away anything that doesn't belong.

## What it does

Save your current inventory arrangement as a "layout" with one command. From then on, InvSort continuously:

- **Sorts** items back into their saved slots whenever they end up in the wrong place
- **Throws away** items that aren't part of the layout, or surplus copies beyond what the layout calls for
- **Throws away** any item on a configurable blacklist, regardless of layout

It works on the main inventory, hotbar, and offhand (slots 9–45). Only one inventory action is performed per tick (configurable delay), so it behaves like a careful player tidying up rather than instantly shuffling everything.

If `rotation` is enabled, the bot turns to face a configured direction before dropping items (so trash lands away from the bot, e.g. into a discard hole) and turns back afterward.

## Commands

All commands are under `invsort`:

| Command | Description |
|---|---|
| `invsort on` / `off` | Enable or disable the module |
| `invsort save` | Save the current inventory as the target layout |
| `invsort clear` | Clear the saved layout |
| `invsort show` | Show the saved layout, slot by slot |
| `invsort blacklist add <item>` | Add an item to the blacklist (always thrown away) |
| `invsort blacklist del <item>` | Remove an item from the blacklist |
| `invsort blacklist addAll <item1>,<item2>,...` | Add multiple items at once |
| `invsort blacklist list` | List blacklisted items |
| `invsort blacklist clear` | Clear the blacklist |
| `invsort delay <ticks>` | Set the delay between inventory actions |
| `invsort dropStack on` / `off` | Drop the whole stack vs. one item at a time |
| `invsort rotation on` / `off` | Enable/disable turning before throwing items |
| `invsort rotation sync` | Set the throw rotation to the bot's current facing direction |
| `invsort rotation <yaw> <pitch>` | Manually set the throw rotation |

## Setup

1. Stand somewhere safe with your inventory arranged the way you want it kept
2. Run `invsort save` to capture that layout
3. (Optional) Set up a discard spot, face it, and run `invsort rotation sync`
4. (Optional) Add junk items you never want with `invsort blacklist add <item>`
5. Run `invsort on`

## Installation

Plugins are only supported on the `java` ZenithProxy release channel (not `linux`).

1. Download the latest `InvSort` jar from [Releases](https://github.com/ItsDuck1/Invsort/releases)
2. Place it in the `plugins` folder alongside the ZenithProxy launcher
3. Restart ZenithProxy

## Building from source

```
./gradlew build
```

The built jar will be in `build/libs`.

To run ZenithProxy locally with the plugin loaded:

```
./gradlew run
```
