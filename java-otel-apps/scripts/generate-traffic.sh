#!/usr/bin/env bash
# Sends a light trickle of requests to exercise the distributed trace path.
# Order → Inventory → Notification

ORDER_URL="${ORDER_URL:-http://localhost:8080}"
INVENTORY_URL="${INVENTORY_URL:-http://localhost:8081}"
NOTIF_URL="${NOTIF_URL:-http://localhost:8082}"

PRODUCTS=("PROD-001" "PROD-002" "PROD-003" "PROD-004")
CUSTOMERS=("CUST-A" "CUST-B" "CUST-C")

echo "Generating traffic... press Ctrl+C to stop."
echo ""

i=0
while true; do
    PRODUCT="${PRODUCTS[$((i % ${#PRODUCTS[@]}))]}"
    CUSTOMER="${CUSTOMERS[$((i % ${#CUSTOMERS[@]}))]}"
    QTY=$(( (i % 5) + 1 ))

    echo "[$(date +%H:%M:%S)] POST /orders  customer=${CUSTOMER} product=${PRODUCT} qty=${QTY}"
    curl -s -o /dev/null -X POST "${ORDER_URL}/orders" \
        -H "Content-Type: application/json" \
        -d "{\"customerId\":\"${CUSTOMER}\",\"productId\":\"${PRODUCT}\",\"quantity\":${QTY}}"

    echo "[$(date +%H:%M:%S)] GET  /inventory/${PRODUCT}"
    curl -s -o /dev/null "${INVENTORY_URL}/inventory/${PRODUCT}"

    echo "[$(date +%H:%M:%S)] GET  /notifications"
    curl -s -o /dev/null "${NOTIF_URL}/notifications"

    echo ""
    i=$((i + 1))
    sleep 10
done
