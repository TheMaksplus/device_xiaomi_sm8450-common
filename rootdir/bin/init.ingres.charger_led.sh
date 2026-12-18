#!/vendor/bin/sh
# Off-mode charging RGB LED battery level indicator for POCO F4 GT (ingres, AW22127)
# 1-19%: Red (RGB 0xFF1744 -> BRG 44ff17)
# 20-79%: Yellow (RGB 0xFFD600 -> BRG 00ffd6)
# 80-99%: Green (RGB 0x00E676 -> BRG 7600e6)
# 100% / Full / Discharging: Off (hwen=0)

LED_DIR="/sys/class/leds/aw22xxx_led"
BAT_DIR="/sys/class/power_supply/battery"

# Wait up to 20s for AW22127 & battery sysfs nodes to appear
waited=0
while [ ! -e "$LED_DIR/cfg" ] || [ ! -e "$BAT_DIR/capacity" ]; do
    waited=$((waited + 1))
    [ "$waited" -ge 20 ] && exit 0
    sleep 1
done

apply_solid() {
    brg="$1"
    echo 1 > "$LED_DIR/hwen" 2>/dev/null
    echo 4 > "$LED_DIR/imax" 2>/dev/null
    for z in 0 1 2 3 4 5 6 7 8; do
        echo "$z $brg" > "$LED_DIR/rgb" 2>/dev/null
    done
    echo 1 > "$LED_DIR/effect" 2>/dev/null
    echo 2 > "$LED_DIR/cfg" 2>/dev/null
}

apply_off() {
    echo 0 > "$LED_DIR/effect" 2>/dev/null
    echo 1 > "$LED_DIR/cfg" 2>/dev/null
}

last_state=""

while true; do
    cap=$(cat "$BAT_DIR/capacity" 2>/dev/null)
    status=$(cat "$BAT_DIR/status" 2>/dev/null)
    hwen=$(cat "$LED_DIR/hwen" 2>/dev/null)

    if [ -z "$cap" ]; then
        sleep 5
        continue
    fi

    if [ "$status" = "Full" ] || [ "$status" = "Discharging" ] || [ "$status" = "Not charging" ] || [ "$cap" -ge 100 ]; then
        state="off"
    elif [ "$cap" -lt 20 ]; then
        state="red"
    elif [ "$cap" -lt 80 ]; then
        state="yellow"
    else
        state="green"
    fi

    if [ "$state" = "off" ]; then
        if [ "$last_state" != "off" ] || [ "$hwen" = "hwen=1" ]; then
            apply_off
            last_state="off"
        fi
    else
        # Re-apply if bucket changed OR if late firmware init dropped hwen=0
        if [ "$state" != "$last_state" ] || [ "$hwen" = "hwen=0" ]; then
            case "$state" in
                red)    apply_solid "44ff17" ;;
                yellow) apply_solid "00ffd6" ;;
                green)  apply_solid "7600e6" ;;
            esac
            last_state="$state"
        fi
    fi

    sleep 10
done
