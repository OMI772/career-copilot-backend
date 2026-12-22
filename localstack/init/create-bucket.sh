#!/bin/bash
# Runs once LocalStack is ready: create the uploads bucket (the app creates its DynamoDB table itself).
awslocal s3 mb s3://career-copilot-uploads
