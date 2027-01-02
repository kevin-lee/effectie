#!/bin/bash

# Runs a command and prints the thread dumps of all running JVMs at the given times, if the command still runs then.
# GitHub kills the command at the time limit of the job and a later step cannot see the JVMs anymore,
# so the dumps must be printed before the limit. They show what a stuck job waits for.
#
# It also prints the memory use every MEMORY_LOG_SECONDS seconds (30 by default),
# because a runner that has no memory left can shut down before the first thread dump.

set -u

if [ "$#" -lt 2 ] || [[ ! "$1" =~ ^[0-9]+(\ [0-9]+)*$ ]]
  then
    echo "Missing or wrong parameters. Please enter the [seconds from the start, in ascending order] and the [command]."
    echo "run-with-thread-dumps.sh \"600 780\" sbt test"
    exit 1
fi

dump_times=$1
shift

print_thread_dumps() {
  echo "============================================"
  echo "Still running after $1 seconds: thread dumps of the JVMs"
  echo "--------------------------------------------"
  local pids
  pids=$(pgrep -x java)
  if [ -z "$pids" ]
  then
    echo "No JVM is running."
  fi
  local pid
  for pid in $pids
  do
    echo "JVM ${pid} (memory in KB, elapsed time, command):"
    ps -o rss=,etime=,args= -p "$pid" | cut -c1-300
    # A JVM that does not answer must not block the dumps of the others.
    timeout 20 jstack -l "$pid" || echo "jstack failed for the JVM ${pid}."
  done
  echo "============================================"
}

watch_command() {
  # Without this trap, sleep keeps running and keeps the output of the step open after the command ends.
  # It asks the shell for the process ID, because the command can end before a variable has it.
  trap 'kill $(jobs -p) 2>/dev/null; exit 0' TERM
  local elapsed=0
  local dump_time
  for dump_time in $dump_times
  do
    sleep "$((dump_time - elapsed))" &
    wait "$!"
    elapsed=$dump_time
    print_thread_dumps "$dump_time"
  done
}

print_memory() {
  local memory
  memory=$(free -m | awk '/^Mem:/ { total = $2; available = $7 } /^Swap:/ { swap = $3 } END { printf "%d of %d MB available, %d MB swap used", available, total, swap }')
  local processes
  processes=$(ps -eo rss=,comm= --sort=-rss | awk 'NR <= 6 { printf "%s%s %d MB", (NR > 1 ? ", " : ""), $2, $1 / 1024 }')
  echo "[memory] ${SECONDS}s: ${memory}, largest processes: ${processes}"
}

watch_memory() {
  trap 'kill $(jobs -p) 2>/dev/null; exit 0' TERM
  while true
  do
    sleep "${MEMORY_LOG_SECONDS:-30}" &
    wait "$!"
    print_memory
  done
}

watch_command &
watcher_pid=$!
watch_memory &
memory_watcher_pid=$!

"$@"
exit_code=$?

kill "$watcher_pid" "$memory_watcher_pid" 2>/dev/null
wait "$watcher_pid" "$memory_watcher_pid" 2>/dev/null

exit "$exit_code"
