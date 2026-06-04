# DevAPIX - API Subscription Service

## Overview
The API Subscription Service handles all aspects of user subscriptions, payment processing, and billing for the DevAPIX platform. It acts as the financial engine, ensuring seamless transactions between API consumers and publishers.

## Key Features
- **Subscription Management**: Tracks user subscriptions to various API plans (Free, Pro, Enterprise, etc.).
- **Payment Gateway Integration**: Fully integrated with Razorpay for secure and reliable payment processing.
- **Subscription Limits & Rate Tracking**: Manages and enforces API usage limits based on the active subscription plan.
- **Deprecation Handling**: Prevents renewals and handles grace periods for deprecated APIs, automatically cleaning up expired subscriptions.
- **Analytics & Reporting**: Provides comprehensive transaction history and analytics for publishers to track their revenue and subscriber base.

## Technology Stack
- **Framework**: Spring Boot 3
- **Database**: PostgreSQL
- **Payment Gateway**: Razorpay SDK
- **Service Discovery**: Netflix Eureka Client

## Running Locally
Requires valid Razorpay API keys configured in the environment or configuration server.
