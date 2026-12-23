# UCI Options

List of all UCI options of the engine.

## Variants

Game Variant parameter

### Option UCI_Chess960

indicates support for Chess960

- default value: false


#### Declaration

```
option name UCI_Chess960 type check default false
```

### Option UCI_AnalyseMode

indicates we are in Analysis Mode

- default value: false


#### Declaration

```
option name UCI_AnalyseMode type check default false
```

### Option UCI_EngineAbout

uci engine about

#### Declaration

```
option name UCI_EngineAbout type string default JackyChess by Matthias Lang, see https://github.com/matthiaslang/jackychess
```

### Option Ponder

ponder mode

- default value: false


#### Declaration

```
option name Ponder type check default false
```

## Caching

Parameter for caching of information during search.

### Option Hash

TT Hash Size in MB

- min: 1
- max: 32768
- default: 128


#### Declaration

```
option name Hash type spin default 128 min 1 max 32768
```

## Limits

Parameter which limit the search or search time in some way.

### Option Threads

the maximum search threads to use for search

- min: 1
- max: 128
- default: 1


#### Declaration

```
option name Threads type spin default 1 min 1 max 128
```

