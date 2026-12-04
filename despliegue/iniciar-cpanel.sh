#!/usr/bin/env bash
set -euo pipefail

DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
JAR="$DIR/PanaderiaPasteleria-0.0.1-SNAPSHOT.jar"
SERVER_PORT="${SERVER_PORT:-2450}"
DB_NAME="${DB_NAME:-panaderia_bd}"
if [[ ! "$SERVER_PORT" =~ ^[0-9]+$ ]] || (( SERVER_PORT < 2401 || SERVER_PORT > 2500 )); then
    printf '%s\n' 'El puerto debe estar entre 2401 y 2500.' >&2
    exit 1
fi
if [[ ! -f "$JAR" ]]; then
    printf '%s\n' 'Coloca este script junto al JAR de PanaderiaPasteleria.' >&2
    exit 1
fi
java -version
if [[ -z "${DB_USER:-}" ]]; then
    read -r -p 'Usuario MySQL creado en cPanel > ' DB_USER
fi
if [[ -z "${DB_PASSWORD:-}" ]]; then
    read -r -s -p 'Contraseña MySQL del servidor > ' DB_PASSWORD
    printf '\n'
fi
if [[ -z "$DB_USER" || -z "$DB_PASSWORD" ]]; then
    printf '%s\n' 'El usuario y la contraseña de MySQL son obligatorios.' >&2
    exit 1
fi
if [[ -z "${APP_JWT_SECRET:-}" ]]; then
    if [[ ! -s "$DIR/.jwt-secret" ]]; then
        (umask 077; head -c 32 /dev/urandom | base64 | tr -d '\r\n' > "$DIR/.jwt-secret")
    fi
    APP_JWT_SECRET=$(cat "$DIR/.jwt-secret")
fi
export SERVER_PORT DB_NAME DB_USER DB_PASSWORD APP_JWT_SECRET
export APP_THYMELEAF_CACHE="${APP_THYMELEAF_CACHE:-true}"
cd -- "$DIR"
nohup java -jar "$JAR" > panaderia.log 2>&1 &
printf '%s\n' "$!" > panaderia.pid
printf 'Se inició el proceso %s en el puerto %s.\n' "$(cat panaderia.pid)" "$SERVER_PORT"
printf '%s\n' 'Comprueba el arranque con tail -n 60 panaderia.log'

