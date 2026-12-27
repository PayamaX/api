package no1.payamax.api.exceptions

import org.springframework.http.HttpStatus

class LoggedUserNeededException : SuperException(HttpStatus.FORBIDDEN, "User needed for this action")
