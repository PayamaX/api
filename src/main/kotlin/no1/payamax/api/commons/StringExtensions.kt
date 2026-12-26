package no1.payamax.api.commons

fun String?.isUsable(): Boolean {
	return !this.isNullOrBlank()
}