---- MODULE Operators ----
EXTENDS Integers, FiniteSets, Sequences

VARIABLE x

Numbers == {1, 2, 3}

Init == x = 0

Next ==
  /\ x' = x + 1
  /\ x' \in Numbers

SeqExample == Append(<<1, 2>>, 3)

CardinalityExample == Cardinality(Numbers) >= 2

TemporalExample == [] [Next]_x

==========================
