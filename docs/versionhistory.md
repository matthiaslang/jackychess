# Versions

## 26.12

official release since 25.12. 
Java 25 is now required to compile and run the engine.

This release contains basically code cleanup, low level optimizations and refactorings and changes need to be useful for
further optimizations for the next coming versions.

New are check extensions and a slightly reduced aspiration window margin to 10. These bring a small elo boost of 19-20 elos.
There are several low level optimizations regarding staged move generation and the hce evaluation, but they do not
bring any significant better elo performance.
the hce uses lazy pst evaluation, but this does not seem to bring reasonable better elo performance.
The engines negamax keeps an improvement flag for evaluation, but this is currently not used and needs still further investigation.


Elo difference to 25.12: 19.5 +/- 12.6, LOS: 99.9 %, DrawRatio: 65.4 %



### 26.10

- hce: removed special end game evaluation code: the code does not bring any benefit anymore; the common hce code seems meanwhile to outperform the special code in any situation. this brings around 5-10 elos boost.


### 26.09.1

- refactored multithread code
- fixed small refactoring bug from 26.09

no estimated ELO gains

### 26.09

- refactored sort order code and staged move generation code to be much cleaner for future changes or improvements
- better cache memory size handling

no estimated ELO gains

### 25.12.1

- Java 21: at least Java 21 is now needed to compile and run the engine
- add check extensions. gives a few Elos
- reduced aspiration window margin to 10. this brings ~20 Elos

## 25.12

Official release since 25.04.
Estimated Elo strength: ~2940, ~80 Elo stronger

### 25.09.2opt004

- refactored code using ints as Color parameter instead of Color Enum in evaluation, code gen and negamax classes. This
  seems to optimize better for the JIT compiler and bring a few elos over long tournaments.
- refactored staged move iteration, doing filtering of encountered moves now lazy. Seem to bring a few Elos...
- fixed fen parsing promotion error from move enc refactoring from 25.09.1


### 25.09.2

- use tt cache to save eval as part of the payload. the xorKey is therefore reduced by 16bit. This may better scale
  the cache memory instead of using a separate (small) eval cache inside the evaluation function.

### 25.09.1

- fixing eval cache using full hash key to prevent wrong cache its. The effect is only very minor during play,
  but nevertheless it makes it a bit more accurate, giving some more elos in long turnaments.
- refactored move encoding using 24bits and clearer encoding scheme (may bring a few elos due to easier code)

### 25.09

- add singular extensions: after a lot of experiments and misunderstandings I got it to work and it gives ~60 Elos.
### 25.08.1

- code cleanup quiescence code
- fixed int overflow issue when setting cache to more than 2024 MB. 

### 25.08

- support for UCI pondering
- code cleanup regarding move validation, maybe gaining some elos..

### 25.07

- lmr: more criterias like history heuristic in reduction calculation: ~15Elo

## 25.04

Official Version since 24.06
Estimated Elo strength: ~2890, ~50 Elo stronger than 24.06.

### 25.03RC04

- changed aspiration window sizing and use depth limiting when reaching beta: ~7Elo
- supporting uci debug mode

### 25.03RC03

- move sorting: added capture history and continuation history with gravity bonus: ~30-40Elo
- move sorting: use best move from last iteration instead hash for sorting ply 1: ~3Elo

### 25.03RC02

- added some new eval parameters which bring after tuning ~15 Elos.


### 25.02

- hce: removed material correction (obsolete due to complexity and drawByMaterial checks) 

### 25.01T

- internal changes: refactorings and impl of tuning command

### 25.01D

- support for uci "go depth" and "go nodes" 
- uci option "maxThreads" changed in "Threads"

### 25.01C

- TT Cache rework
  - better distribution of hash values
  - a bit more precise percentage usage of hash memory
- Code Cleanup regarding search parameter
- 

### 25.01A

- Support for uci go searchmoves directive
- fixed bug with uci stop command returning bestmove twice
- fixed bug when parsing unknown go directives....

### 25.01

- Restructured the project and split into more maven modules to better separate tuning/test and engine code
- fixed Early Queen evaluation, no elo gain though
- 


No changes in playing strength.

## 24.06

Official Version since 24.04
Estimated Elo strength: ~2840, ~40 Elo stronger than 24.04.

- removed move ordering by pst: in retests this has not shown any effect. In contray - removing it seem to
  give a few more Elo.
- retuned again with lichess-big3-resolved.book data and smaller delta (0.000000001). This gives again some Elos (~8)

### 24.05

- retuned all evaluation parameters with a new test data set (lichess-big3-resolved.book).
  Amazingly this brings a boost of 30-40 Elos.


## 24.04

Official Version since 23.12.
Estimated Elo strength: ~2800, ~70 Elo stronger than 23.12.

- main ELO improvement comes from threats evaluation. This was already existing, but deactivated all the time by accident. Now it is properly activated ;)
- several small improvements which gives a few ELOs
- a lot of refactoring and cleanup of the code (without any ELO improvements)


### 23.12.9

- activated threats evaluation: due to a mistake (I am a fool), the threats evaluation was disabled all the time in previous versions.
  Now that it is really executed it gives an ELO boost of ~50 Elos.

compare to 23.12.8:
Elo difference: 51.6 +/- 24.8, LOS: 100.0 %, DrawRatio: 34.3 %

compare to 23.12:
Elo difference: 77.0 +/- 12.6, LOS: 100.0 %, DrawRatio: 33.5 %

### 23.12.8

Refactorings without ELO change:

- split tuner into separate maven module
- simple tuner command project


### 23.12.7

Refactorings:

- refactored staged move generation: refactored to use less methods and ease "single move stages". 
  No real Elo gain expected from this change.
- using annotation based evalutation configuration:
  - cleaned up parameter and file naming to match better with annotation based config
  - tuning code refactored to use annotation based configuration
  - clean up obsolete code
  - no Elo gain

### 23.12.6

- history heuristic: exclude check positions from history.

        Score of jacky23.12.5-H01 vs jacky23.12.5: 1846 - 1698 - 2590  [0.512] 6134
        ...      jacky23.12.5-H01 playing White: 1037 - 781 - 1249  [0.542] 3067
        ...      jacky23.12.5-H01 playing Black: 809 - 917 - 1341  [0.482] 3067
        ...      White vs Black: 1954 - 1590 - 2590  [0.530] 6134
        Elo difference: 8.4 +/- 6.6, LOS: 99.4 %, DrawRatio: 42.2 %
        SPRT: llr 2.98 (101.1%), lbound -2.94, ubound 2.94 - H1 was accepted

### 23.12.5

- cleanup negamax pvs search recursion: always search pv with full depth
        
        Elo difference: 11.4 +/- 9.1, LOS: 99.3 %, DrawRatio: 43.5 %


### 23.12.4

Fixing/cleanup killer move usage: resetting killers of children during recursive search. resetting killers on start of search

        Elo difference: 19.1 +/- 13.6, LOS: 99.7 %, DrawRatio: 45.1 %


### 23.12.3

- code cleanup: removed meanwhile unused interfaces, methods, classes and related application options. No elo gain.


### 23.12.2

retuned most parameters. brings a few elos (in self compare 10-15, to other engines less ~8).


### 23.12.1

- code cleanup staged move generation: no elo gain.
- code cleanup en passant capture move encoding

## 23.12

Official Version since 23.06.
Estimated Elo strength: ~2760, ~80 Elo stronger than 23.06.

Summary of changes compared to 23.06:

- more evaluation terms
  - space evaluation
  - king safety evaluation
  - complexity evaluation
  - retuning evaluation parameter
- better thread handling for short time games
- refactoring of code


### 23.06.6.1

- fixed severe threading semaphore issue which come in 23.06.4 for fixing short time games: This caused issues in cutechess tournaments if cutechess got interrupted with hanging java threads. Solution is now to acquire the semaphore with a timeout to not hang endless.
 

### 23.06.6

- space evaluation
  
Elo:
  - space evaluation brings only very low benefits, nearly unmeasurable, maybe around 10 Elos on very long tournaments...


### 23.06.5

- king safety evaluation
- complexity evaluation
- small refactorings

Elo: 
  - +~20 compared to 23.06.4
  - +~50-60 compared to 23.06

### 23.06.4

- jacky has now proper support for short time games. Before that uci "stop" commands have been delayed and caused issues returning wrong "bestmove" results.
- refactored code & code cleanup

### 23.06.3

- small refactorings, cleanups
- retuned pawn evals

### 23.06.2

- refactoring and cleanup of code
- small fix in pawn evaluation of neighbours

### 23.06.1

- Refactoring of evaluation parameters to have more distinction between mg/eg values.
- Tuning of tropism evaluation parameters. Seem to bring a few Elos... (~10-15)
- Refactoring and cleanup of tuning code

## 23.06

Official Release since 0.13.4.
Estimated Elo strength: ~2680, ~100 Elo stronger than 0.13.4.

Summary of changes compared to 0.13.4:

- more pawn evaluation
- pawn cache
- retuned evaluation parameter using different training data
- small improvements and cleanups

The version number switched now to uses Year/Month (YY.MM) to represent roughly the release time.  

### 0.14.12

- retuned again with training data (ccrl3100): brings ~20 Elos.

### 0.14.11

- retuned all evaluation parameters
- comparison to 0.14.3: ~87 Elos
- comparison to 0.14.10: ~37 Elos

### 0.14.10

- pawn cache stores passed pawns; brings a few elos...

### 0.14.9
             
- comparision to 0.14.3: ~70 Elos
- pawns cache: brings ~25 Elos
- passed pawns and retuned values
- quiescence code cleanup: brings ~10 Elos

### 0.14.6

- removed most of the positional blockage evaluations, since the have not brought anything in retests: gives ~10 Elos

### 0.14.5

more pawn evaluation with retuned parameters: +20-40 Elo

      
## 0.14.3

Official Release since 0.13.4. 
Estimated Elo strength: ~2580, ~220 Elo stronger than 0.13.1.

Summary of changes compared to 0.13.1:

- Fischer Random Chess (Chess960) Support
- null move verification (~20 Elos)
- probeCut (~10-15 Elos)
- staged move generation (~20 Elos)
- order quiets by PST (~10-20 Elos)
- several optimizations on lmr criterias
- evaluation of threats
- retuned all evaluation parameters together with threats
- fixed overflow bugs
- fixed FRC castling issues with parsing fen castlings and converting castling moves

### 0.13.9

- null move uses verification (brings ~20 elos)
- probeCut (brings ~10-15 elos)
- staged move generation (brings ~20 Elos)
- reduced eval cache to save mem (and the bigger cache doesnt seem to bring anything)

- RC02: ~2577 Elo, ~217 ELO stronger than 0.13.1

### 0.13.8

- rewritten optional staged move generation. Does currently not bring any benefit

### 0.13.7

- RC01: ~2540 Elo, ~180 ELO stronger than 0.13.1 

#### 0.13.6-012

- slightly changed criterias for lmr. seems to bring again ~30 compared to 0.13.6-010

#### 0.13.6-010

- reworked late move reduction using reduction table with higher reductions. seem to bring ~30 Elos

#### 0.13.6-001

- add late move pruning and see pruning. brings >50 Elos.

### 0.13.6
    
#### 0.13.5-030

- experimental: reworked move iteration, to skip moves before doing them on the board. seems to give some elos.

#### 0.13.5-020

- experiment: static null move margins and return value adjusted. seem to give some elos

#### 0.13.5-010

- experiment: futility margins ajdusted. seem to give some Elos

### Version 0.13.5

- evaluation of threats
- re-tuned evaluation parameter configuration for all parameters except material
  Seems to bei ~40 Elo better than the 0.13.0 parameter set

~44 Elo better than 0.13.1


#### Version 0.13.4-102

- null move: changed condition for "zugzwang": brings ~15-20 Elos

#### Version 0.13.4-101

- fixed razoring

#### Version 0.13.4-100

- reworked statistics logging

## Version 0.13.4
                  
Official release which supports Fischer Random Chess (Chess960) as variant

- fixed board copy issue in FRC

### Version 0.13.3

- some low level optimizations around castling due to changes of FRC support
  - the FRC changes in 0.13.2 slowed down the version a bit.
  - performance should be now again nearly equal to 0.13.1.


### Version 0.13.2

- supports Fischer Random Chess (Chess960) as variant

## Version 0.13.1

- fixed promotion to knight bug 
                                                          

## Version 0.13.0

Official Release after 0.12.0
                             
Sumarize of Changes: 
                                                         
- Using Java 11 as Minimum Java Version now
- Tuning of Evaluation Parameter
- fixing Timing issue found by GrahamCCRL 
- Code Cleanup

Should be ~80 more Elos compared to 0.12.0, so somewhere around ~2330

#### Version 0.12.2-005

- hold cache static and dont recreate after each game

#### Version 0.12.2-004
                            
- code cleanup and refactorings

#### Version 0.12.2-003

- remove pv sorting and all code which tries to extend the pv line to the calculated depth as it is now anyway only for informational purpose
  - sort order does not use pv for sorting anymore, since the sorting by tt move is a generalization of this concept.
  - makes the code a bit cleaner and easier in that area
  - pv line is only for informational purpose now, and only for UCI output
  - pv line is now always checked for validity and shortened if necessary, so we have no cutechess warnings about this anymore
  - gives some ELO points, I think because of reduced code in that area...

Elo: +16-32



### Version 0.12.2

- tuning of evaluation pst values. Brings ~70 elos.


## Version 0.12.0

Official Release, same as 0.11.11.

Main difference to 0.10.0:

- fixed draw by repetition issue
- IID only used on higher depths; seem to bring some Elos...
- PST prodProduct calc optimization.
- special end game functions for common basic end games
- multi threading using lazy SMP

Elo Difference to 0.10.0: +187

### Version 0.11.11

RC02 for next official release.

- fixed draw by repetition issue: internal board copy method has not copied move history, therefore winning situations lead often to draws.
- 

Elo difference: ~30 compared to 0.11.10

### Version 0.11.10

- IID only used on higher depths; seem to bring some Elos...
- PST prodProduct calc optimization. brings ~60 ELO compared to 0.11.9

Elo difference: ~60 compared to 0.11.9 

### Version 0.11.9      

RC01 for next official release.

- experimental move order change to sort bad captures at least
- fixed bug parsing UCI fen position: under certain circumstands a move string has been misinterpreting as en passant move.
- fixed bug with draw by material: only return draw score for higher plies than 1 to properly return a best move

Elo difference: 85.8 compared to 0.10.0

Elo difference: 107.5 4 Threads vs 1 Thread



### Version 0.11.8

- more special end game functions

### Version 0.11.7

- special end game eval function for KX vs K

### Version 0.11.6.5

- refactored code around the Move Interface
- optimized eval cache
- experiments with futility pruning by See (not used, doesnt bring anything)

### Version 0.11.6.4

- first simple draw by material detection during negamax search

- experimental staged move gen. not used since it does not bring anything for now. 

### Version 0.11.6.1

- cleaned up sorting a bit; dont use ply 0 move scores for sorting; higher sorting for queen promotion

### Version 0.11.6

- internal iterative deepening (doesnt bring currently anything...)

### Version 0.11.5

- undo experimental worker adjusting depth
- refactored code in mobility evaluation

### Version 0.11.4

- experimental worker adjusting depth in multithread mode (again..).......

### Version 0.11.3

- experimental worker adjusting depth in multithread mode....
- some refactorings


### Version 0.11.2

- cache size as UCI option
- illegal pvs are now corrected (again)
- multi threading test version: lazy SMP with 4 threads seem to bring benefits with 4x bigger cache.

### Version 0.11.1

- using smaller aspiration windows and more increments. Seem to bring some small benefits (~7 Elos).


## Version 0.10.0

Official release. It plays ~2000 elos. 

- cleaned up Uci options.

### Version 0.9.33

- move list iteration clean up
- tt cache probe in quiescence

### Version 0.9.32

- counter move heuristic

### Version 0.9.31    0.10.0.RC04

- fixed tt cache upper/lower bounds issue
  - fixed lower/upper bound flag mistake
  - fixed saving of exact values
  - dont save tt values in quiescence


### Version 0.9.30

- move generation in quiescence to only generate captures

### Version 0.9.29

- reworked tt cache
- cleaned up quiescence

### Version 0.9.28

- Experimental Lazy SMP disabled by default. Doesnt bring anything so far. Seems we have anyway weird problems with tt caching (e.g ttcach3)
  and pv extraction. This seems also the reason why SMP doesnt speed up search.
- material based end game evaluation: one first rule for KX vs K.                                            

### Version 0.9.27

- refactoring: eval cache is now thread safe

### Version 0.9.26  0.9.26.02 0.10.0.RC03

- static search thread context holding move list instances for preparation for multi threading. therefore slightly faster
  than 0.9.25.
- disabled late move pruning from 0.9.25 as it makes it worser

### Version 0.9.25

- late move pruning. but does not seem to bring any benefit in elos or is nearly not measurable. Seem to be worse.
  so we should disable it for now...

### Version 0.9.24  0.10.0.RC02
               
- skip low promotions in quiescence. seem to bring some elos compared to previous version....

### Version 0.9.23

- refine static Eval during search for some pruning things (seems to bring some elos)

### Version 0.9.22  0.10.0.RC01

- move ordering of captures uses see instead of blind

### Version 0.9.21

- some bitboard code optimizations saving some time

### Version 0.9.20

- some bb move do/undo opts saving some time and giving some strength
- 

### Version 0.9.19

- evaluation: eval some special blockage patterns
- changed handling of repetitions
- mate distance pruning


## Version 0.9.18

The last versions have been mainly refactorings using now Bitboard and the respective move generation using magic
bitboards. Not everything in the code is optimized for bitboards, yet, but its an ongoing task.

This Version seems now roughly ~200 Elo stronger than the last official release 0.9.14, so the estimate is ~1650 Elo.

                                                            
- Late move reductions 
- Null move pruning and static null move reduction
- Razoring
- Delta cut off in quiescence
- pseudo legal move generation for faster move generation when not all moves are traversed
- parameterized handcrafted evaluation function (based on CPW) which is slightly better or at least equal than the old pst evaluation
- move sorting: captures are sorted by BLIND algorithm to find good captures. this seems to improve the pruning

     
#### bugfix

- fixed issue delivering illegal pv moves after a check mate;



### Version 0.9.16

- bitboard implementation
  - move generation uses magic bitboards
  - check checker uses bitboards

move generation and search should therefore a bit faster, overall search should be ~25% faster.



### Version 0.9.15.1

- fixed history heuristic
  - history heuristic is now scaled by "bad" history heuristics
  - seems to gain now something by sprt testing ~40 Elos

### Version 0.9.15

- cleaned up and fixed mvvLva code. Seems to give slightly better pruning.

## Version 0.9.14  first official stable release

- fixed issue when running engine within a batch file: uci quit has not exit process (because of other threads still running)
- log files are by default not written, but only if java property jacky.logging.activate is set to true.
- minor internal code refactorings


### Version 0.9.13

- fixed stupid bug in time calculation which produced much too high values which exceeded the complete rest time.

### Version 0.9.12

- fixed missing promotion letter on best move
- reworked time control calucation for blitz chess a bit

### Version 0.9.11

- fixed UCI time control options: wtime, btime, winc, binc have been ignored if movestogo has not been set

### Version 0.9.10

- cleaned up unused code (old Move classes, etc)
- optimized move lists and move classes
- experimental code available as options:
  - null move pruning. not activated by default, as it doesnt seem any benefit so far.
  - late move reductions. not activated by default as it doesnt bring any benefit so far.
  - hash move ordering: doesnt bring anything (since it is always the same as the pv move)


    Stockfisch Level 5 (Elo ~ 1630): 10s move: wins    
    Stockfisch Level 5 (Elo ~ 1630): 2s move: wins 75%


### Version 0.9.9

- reworked patt checks
  - is now independant of evaluation function
  - fix: did not work in quiescence for the new evaluation function



    Stockfisch Level 5 (Elo ~ 1630): 10s move: wins 70%   
    Stockfisch Level 5 (Elo ~ 1630): 2s move: wins 70%   


### Version 0.9.8.2

- fix: missing reset in board stats generator lead to evaluate to wrong patt situations



### Version 0.9.8.1

- experimental rewrite of move class and movelist (as uci option)
- some opts for en passant moves saving some mem per move in general.
- experimental aspiration window (as uci option)
- reuse TT Cache for the complete game with aging


- there seems to be a problem with search not to deliver best move under som circumstands.
  - seems to happen in endgames, maybe because when detecting draw by repetition or mate it does not set best move...

with the new move list impl and aspiration, it seem to be a bit better than before on turnaments with 15s time per move.
On lower time turnaments 2s etc. there does not seem any benefit.



    Jacky 0.9.7 vs 0.9.8.1         : Turnament 5min: jacky 0.9.8.1 
    Stockfisch Level 4 (Elo ~ 1560): 10s move: wins 85%


### Version 0.9.8

- slightly better move ordering

### Version 0.9.7

- fix generation of non quiet moves which where introduced probably in 0.9.4.


    Stockfisch Level 4 (Elo ~ 1560): 10s move: jacky wins 60% of Games

### Version 0.9.6

- small code changes tt caching


### Version 0.9.5

- killer move heuristic
- clean up & rework move ordering (especially mvvlva)


### Version 0.9.4

- fixed problem in quiescence: incorrectly decided to have check mate
- reworked legal move filtering


    Stockfisch Level 4 (Elo ~ 1560): 10s move: jacky wins 60% of Games

### Version 0.9.3

Experimental history heuristic for move ordering

    Stockfisch Level 2 (Elo ~ 1420): 10s move: jacky wins
    Stockfisch Level 3 (Elo ~ 1490): 10s move: jacky wins
    Stockfisch Level 4 (Elo ~ 1560): 10s move: jacky loss 70% of Games
### Version 0.9.2

Slightly faster move generation using piece list instead of iterating complete board.

### Version 0.9.1

TT Cache fixed and seems now working properly.

### Version 0.9.0

new pst evaluation seems to play better: beats old Version 0.8.2 in turnaments.

    Stockfisch Level 2 (Elo ~ 1420): 10s move: ~50:50
    Stockfisch Level 2 (Elo ~ 1420): 15s move: ~60:40 ; Jacky seems to be bit better                        


### Version 0.8.2

First real "stable" version with "stable" algorithms playing reasonable strong.

#### Turnament Measurement: 10s per move:

    Stockfish Level 1 (Elo ~ 1350): wins
    Stockfisch Level 2 (Elo ~ 1420): sometimes wins...

