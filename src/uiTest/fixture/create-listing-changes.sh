#!/usr/bin/env bash
# Replaces the fixture repository's files with a small shop project and its changes, for the
# Marketplace listing screenshots. `create-fixture-repo.sh <directory> --reset` puts the fixture back.
#
#   create-listing-changes.sh <directory>
set -euo pipefail

repo=${1:?usage: create-listing-changes.sh <directory>}
cd "$repo"

git reset --quiet --hard "$(git rev-list --max-parents=0 HEAD)"
git clean --quiet --force -d
git rm --quiet -r .

kt=src/main/kotlin/shop
mkdir -p "$kt/checkout" "$kt/payment" "$kt/catalogue"

write() { printf '%s\n' "$2" > "$1"; }

write "$kt/checkout/CheckoutService.kt" 'package shop.checkout

class CheckoutService(private val validator: OrderValidator) {
    fun checkout(order: Order) = validator.validate(order)
}'
write "$kt/checkout/OrderValidator.kt" 'package shop.checkout

class OrderValidator {
    fun validate(order: Order) = order.lines.isNotEmpty()
}'
write "$kt/checkout/Order.kt" 'package shop.checkout

data class Order(val lines: List<String>)'
write "$kt/payment/PaymentGateway.kt" 'package shop.payment

interface PaymentGateway {
    fun charge(amountPence: Long): Boolean
}'
write "$kt/payment/CardPayments.kt" 'package shop.payment

class CardPayments : PaymentGateway {
    override fun charge(amountPence: Long) = amountPence > 0
}'
write "$kt/catalogue/ProductSearch.kt" 'package shop.catalogue

class ProductSearch {
    fun find(query: String) = emptyList<String>()
}'
write README.md '# Shop'
git add --all
git commit --quiet --message 'Shop'

# Staged: already part of the next commit.
write "$kt/catalogue/ProductSearch.kt" 'package shop.catalogue

class ProductSearch {
    fun find(query: String) = emptyList<String>().filter { query in it }
}'
git add "$kt/catalogue/ProductSearch.kt"

# Unstaged, to be put into staging groups.
write "$kt/checkout/OrderValidator.kt" 'package shop.checkout

class OrderValidator {
    fun validate(order: Order) = order.lines.isNotEmpty() && order.lines.size <= MAX_LINES

    private companion object {
        const val MAX_LINES = 100
    }
}'
write "$kt/checkout/CheckoutService.kt" 'package shop.checkout

class CheckoutService(private val validator: OrderValidator) {
    fun checkout(order: Order): Boolean {
        require(validator.validate(order)) { "Invalid order" }
        return true
    }
}'
write "$kt/payment/PaymentGateway.kt" 'package shop.payment

interface PaymentGateway {
    fun charge(amountPence: Long, attempts: Int = 3): Boolean
}'
write "$kt/payment/CardPayments.kt" 'package shop.payment

class CardPayments : PaymentGateway {
    override fun charge(amountPence: Long, attempts: Int) =
        (1..attempts).any { amountPence > 0 }
}'

# Unstaged, left out of every group.
write "$kt/checkout/Order.kt" 'package shop.checkout

data class Order(val lines: List<String>, val customerId: String)'
