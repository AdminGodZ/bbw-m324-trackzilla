#!/usr/bin/env bash
# Lädt die Maven-Distribution des Wrappers mit Timeout und Wiederholungen.
# Hintergrund: Der Download von repo.maven.apache.org ist auf den Runnern gelegentlich
# fehlgeschlagen oder hing ~13 Minuten (wget ohne Timeout). Danach ist ./mvnw lokal verfügbar.
# Die Distribution (~/.m2/wrapper) liegt danach im Maven-Cache der Workflows (actions/cache).
set -u

for attempt in 1 2 3; do
  if timeout 120 ./mvnw -B -v; then
    exit 0
  fi
  echo "::warning::Maven Wrapper: Download fehlgeschlagen (Versuch $attempt von 3), neuer Versuch in 15 s"
  rm -rf "$HOME/.m2/wrapper/dists"
  sleep 15
done

echo "::error::Maven Wrapper konnte die Maven-Distribution nicht laden"
exit 1
